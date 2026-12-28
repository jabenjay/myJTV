package com.jaben.jtv.data

import android.content.Context
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import android.util.Base64
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.StringReader
import java.net.HttpURLConnection
import java.net.IDN
import java.net.URI
import java.net.URL
import java.net.URLEncoder
import java.util.Locale
import java.util.UUID
import javax.crypto.Cipher
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec

class TvBoxRepository(context: Context) {

    private val prefs = context.getSharedPreferences("jools_tvbox_repo", Context.MODE_PRIVATE)

    private val appContext = context.applicationContext
    private val spiderManager by lazy { TvBoxSpiderManager(appContext) { appendSearchLog(it) } }
    private val siteSpiderJarMap = java.util.concurrent.ConcurrentHashMap<String, String>()

    private val searchLogBuffer = java.util.Collections.synchronizedList(mutableListOf<String>())
    private val searchLogTimeFmt = java.text.SimpleDateFormat("HH:mm:ss.SSS", Locale.ROOT)

    fun clearSpiderInstances() {
        spiderManager.clearInstances()
    }

    suspend fun prewarmSpiderPlugins(cfg: TvBoxParsedConfig) {
        if (!getEnableJarSpider()) return
        val prioritized = cfg.sites
            .filter { !it.isHttpDirectSupported && !it.isXbpqOrXyq && it.isSpiderPlugin && it.searchable }
            .sortedByDescending { isCloudDrivePrioritySite(it) }
            .take(10)
        if (prioritized.isNotEmpty() || cfg.spider.isNotBlank()) {
            spiderManager.prewarmPlugins(prioritized, cfg.spider)
        }
    }

    fun clearSearchLogs() {
        searchLogBuffer.clear()
    }

    fun appendSearchLog(msg: String) {
        val ts = synchronized(searchLogTimeFmt) { searchLogTimeFmt.format(java.util.Date()) }
        synchronized(searchLogBuffer) {
            if (searchLogBuffer.size >= 400) {
                searchLogBuffer.removeAt(0)
            }
            searchLogBuffer.add("[$ts] $msg")
        }
        if (msg.startsWith("[JAR-") || msg.startsWith("[SPIDER-") ||
            msg.startsWith("[ERR-JAR]") || msg.startsWith("[EMPTY-JAR]") || msg.startsWith("[SKIP-JAR]")
        ) {
            runCatching {
                val f = java.io.File(appContext.filesDir, "last_search_trace.txt")
                if (f.length() < 32 * 1024L) {
                    f.appendText("  * $msg\n")
                }
            }
        }
    }

    fun getSearchLogsText(): String = synchronized(searchLogBuffer) {
        if (searchLogBuffer.isEmpty()) "暂无搜索日志，请先执行一次影片搜索。"
        else searchLogBuffer.joinToString("\n")
    }

    private val tvBoxSslSocketFactory: javax.net.ssl.SSLSocketFactory? by lazy {
        runCatching {
            val tm = arrayOf<javax.net.ssl.TrustManager>(object : javax.net.ssl.X509TrustManager {
                override fun checkClientTrusted(chain: Array<java.security.cert.X509Certificate>, authType: String) {}
                override fun checkServerTrusted(chain: Array<java.security.cert.X509Certificate>, authType: String) {}
                override fun getAcceptedIssuers(): Array<java.security.cert.X509Certificate> = emptyArray()
            })
            val sc = javax.net.ssl.SSLContext.getInstance("TLS")
            sc.init(null, tm, java.security.SecureRandom())
            sc.socketFactory
        }.getOrNull()
    }

    private val tvBoxHostnameVerifier = javax.net.ssl.HostnameVerifier { _, _ -> true }

    private val mergedSitesFile = java.io.File(appContext.filesDir, "tvbox_merged_sites_v1.json")
    private val mergedSitesMutex = Mutex()
    @Volatile
    private var mergedSitesCache: List<TvBoxSite>? = null
    private val gson = Gson()

    private val searchDispatcher by lazy {
        val tf = java.util.concurrent.ThreadFactory { r ->
            Thread({
                runCatching { android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_BACKGROUND) }
                r.run()
            }, "jtv-search-worker").apply {
                isDaemon = true
                priority = Thread.MIN_PRIORITY + 1
            }
        }
        java.util.concurrent.Executors.newFixedThreadPool(12, tf).asCoroutineDispatcher()
    }


    companion object {
        const val PRESET_FANTAIYING_ID = "preset_fantaiying"
        const val PRESET_FANTAIYING_URL = "http://www.饭太硬.cc/tv"
        private val FANTAIYING_FALLBACK_URLS = listOf(
            "http://www.饭太硬.cc/tv",
            "http://www.xn--z7x900a.cc/tv",
            "http://www.xn--z7x900a.com/tv",
            "http://www.饭太硬.com/tv",
            "http://xn--z7x900a.top/tv",
            "http://饭太硬.top/tv",
            "https://www.xn--z7x900a.com/tv",
            "https://www.饭太硬.com/tv"
        )

        private val FEIMAO_FALLBACK_URLS = listOf(
            "http://肥猫.com",
            "https://肥猫.com",
            "http://www.xn--z7x900a.com",
            "http://肥猫.live/tv",
            "https://肥猫.live/tv",
            "http://我不是.摸鱼儿.top",
            "http://cdn.qiaoji8.com/tvbox.json"
        )

        private const val KEY_SUBSCRIPTIONS = "tvbox_subscriptions"
        private const val KEY_SEEDED_V2 = "tvbox_seeded_v3"
        private const val KEY_SEEDED_V4 = "tvbox_seeded_v4"
        private const val KEY_REMOVED_FEIMAO_V5 = "tvbox_removed_feimao_v5"
        private const val KEY_ACTIVE_SUB_ID = "tvbox_active_sub_id"
        private const val KEY_CACHED_CONFIG_PREFIX = "tvbox_cached_cfg_"
        private const val KEY_CACHED_CONFIG_BASE_PREFIX = "tvbox_cached_cfg_base_"
        private const val KEY_HISTORY = "tvbox_watch_history"
        private val RE_SEASON_OR_PART_BRACKET = Regex("""(?i)^(?:第\s*[一二两三四五六七八九十\d]+\s*[季部辑]|season\s*\d{1,2}|s\d{1,2})$""")
        private val RE_BRACKET_TAG = Regex("""[（(\[【]([^）)\]】]{1,24})[）)\]】]""")
        private val RE_TRAILING_TECH = Regex("""(?i)[\s._-]+(?:8k|4k|2k|2160p|1080p|720p|480p|hd|bd|tc|ts|web-?dl|webrip|bluray|bdrip|remux|h\.?265|h\.?264|x265|x264|hevc|av1|hdr10\+?|hdr|10bit|8bit|60fps|120fps|臻彩|杜比|高码|国语|粤语|中字|双语|未删减|完整版|全集|完结)$""")
        private val RE_TRAILING_YEAR = Regex("""[\s._-]+(?:19|20)\d{2}$""")
        private val RE_CN_SEASON_PART = Regex("""第\s*([一二两三四五六七八九十\d]+)\s*([季部])""")
        private val RE_EN_SEASON = Regex("""(?i)(?:^|[\s._-])season\s*0*(\d{1,2})(?=$|[\s._-])""")
        private val RE_S_SEASON = Regex("""(?i)(?:^|[\s._-])s0*(\d{1,2})(?=$|[\s._-])""")
        private val RE_TITLE_PUNCT = Regex("""[\s·:：\-—_~!！?？,，.。"`、/\\|]+""")
        private val RE_MULTI_SLASH = Regex("/+")
        private val RE_VIDEO_EXT = Regex("""(?i)\.(?:mp4|mkv|avi|ts|m2ts|mov|flv|wmv|webm|rmvb|iso|mpg|mpeg|m4v)$""")
        private val RE_OL_SEASON_DIR = Regex("""^(?:s\d{1,2}|season\s*\d{1,2}|第\s*[一二两三四五六七八九十\d]+\s*[季部])$""", RegexOption.IGNORE_CASE)
        private val RE_HAS_SEASON = Regex("""(?i)(?:第\s*[一二两三四五六七八九十\d]+\s*[季部]|season\s*\d{1,2}|(?:^|[\s._-])s\d{1,2}(?=$|[\s._-]))""")
        private const val KEY_ACTIVE_SITE_KEY = "tvbox_active_site_key"
        private const val KEY_ACTIVE_REPO_URL = "tvbox_active_repo_url"
        private const val KEY_SEARCH_HISTORY = "tvbox_search_history"
        private const val KEY_BLOCK_ADULT_CONTENT = "tvbox_block_adult_content"
        private const val KEY_ADULT_FILTER_V4 = "tvbox_adult_filter_v4"
        // 站点与影片内容通用的强成人特征词（避免误杀正常电影名）
        private val ADULT_COMMON_KEYWORDS = listOf(
            "18+", "18禁", "18岁", "🔞",
            "成人", "色情", "情色", "伦理", "理论片", "福利", "三级片", "三级", "限制级",
            "里番", "肉番", "禁漫", "涩漫", "涩图", "瑟瑟", "色色", "色播", "色花堂", "色中色",
            "撸管", "撸啊撸", "老司机", "黄片", "黄色", "小黄书",
            "无码", "有码", "国产自拍", "日韩无码", "欧美色情", "偷拍", "性爱", "约炮", "约啪",
            "探花", "泄密", "网曝", "门事件", "绿帽", "换妻",
            "h漫", "h动漫", "大尺度", "午夜剧场", "深夜福利",
            "麻豆", "蜜桃传媒", "精东影业", "天美传媒", "果冻传媒", "星空传媒",
            "大象传媒", "爱豆传媒", "皇家华人", "乌鸦传媒", "国产传媒", "糖心", "玩偶姐姐", "兔子先生",
            "杏吧", "草榴", "海角社区", "第一会所", "四虎",
            "91视频", "91porn", "91制片", "91麻豆", "91cm", "抖阴", "暗网", "黑料", "51吃瓜", "51吸瓜", "吸瓜",
            "性巴克", "黄仓库", "大香蕉", "狼友", "丝瓜视频", "香蕉视频", "黄瓜视频", "辣椒视频", "秋葵视频", "榴莲视频",
            "写真", "秀人", "尤果", "森萝", "女优", "巨乳", "爆乳", "波霸", "人妻", "少妇",
            "乱伦", "熟女", "潮吹", "内射", "口交", "颜射", "足交", "乳交", "自慰", "调教", "情趣",
            "丝袜诱惑", "美腿丝袜", "制服诱惑", "黑丝诱惑", "av解说", "av在线", "国产av", "日本av", "日韩av", "欧美av",
            "草逼", "操逼", "做爱", "爆操", "抽插", "嫩逼", "骚逼", "肉棒", "鸡巴", "白虎", "美鲍", "丝足",
            "淫水", "淫荡", "淫娃", "欲女", "艳母", "春宫", "番号", "中文字幕无码", "步兵无码",
            "adulcatcr", "avbox", "lubin776",
            "森林资源", "乐播资源", "玉兔资源", "奥斯卡资源", "老鸭资源", "滴滴资源", "鲨鱼资源",
            "奶香香", "香奶儿", "黄瓜资源", "色猫", "色南国", "色窝", "辣椒资源", "花魁",
            "百万资源", "大地资源", "美少女资源", "淫水机", "鸡坤", "探探资源", "酷伦理",
            "优优资源", "白嫖资源", "小湿妹", "小鸡资源", "155资源", "jkun",
            "桃花资源", "番茄资源", "百花资源", "草莓资源", "茄子资源", "菠萝资源", "樱桃资源", "花椒资源", "老王资源",
            "hongkongdoll", "hkdoll", "nanataipei", "nana_taipei", "fansone", "jvid",
            "tokyohot", "tokyo hot", "caribbeancom", "1pondo", "heyzo", "pacopacomama", "10musume"
        )
        // 仅用于站点名/订阅名/URL/分类名的额外特征词（防止误杀正常影视片名如《挪威的森林》）
        private val ADULT_SITE_EXTRA_KEYWORDS = listOf(
            "午夜", "深夜", "羞羞", "污污", "夜色", "红杏", "春色", "嫩模", "本子", "吃瓜",
            "乐播", "玉兔", "老鸭", "滴滴", "鲨鱼", "大奶", "鲍鱼", "蝌蚪", "小黄鸭",
            "撸先生", "撸射", "夜猫", "夜来香", "水蜜桃", "淫",
            "senlin", "lebo", "yutu", "aosika", "laoya", "didizy", "shayu", "naixiang",
            "dadizy", "huakui", "fanhao", "155zy", "semao", "huangcang", "xxzy", "avzy",
            "sezy", "ckzy", "bwzy", "siwazy", "xsmzy", "ttzy", "lajiaozy", "xiangjiaozy",
            "91md", "91jp", "py_91", "tangxin", "madou", "caoliu", "sehuatang", "51cg", "heiliao",
            "fuli", "lunli", "sebo",
            "大地", "桃花", "百花", "番茄采集", "快猫", "久久", "久草", "青青草", "精品资源", "91资源", "51资源", "69资源", "1024资源", "2048资源",
            "taohua", "fanqiezy", "baihuazy", "dadiziyuan", "caomeizy", "qiezizy", "jiucao", "qingqingcao", "99re", "dadi"
        )
        private val ADULT_CATEGORY_KEYWORDS = listOf(
            "伦理", "理论", "福利", "三级", "情色", "色情", "成人", "写真", "午夜", "深夜",
            "无码", "有码", "自拍", "偷拍", "传媒", "麻豆", "里番", "禁片", "限制级",
            "热舞", "秀人", "女优", "中文字幕", "18+", "18禁", "av", "jav"
        )
        private val ADULT_SITE_WORD_REGEX = Regex(
            """(?i)(?:^|[^a-z0-9])(av|jav|porn|pornhub|xvideos|xnxx|xhamster|redtube|youporn|xxx|nsfw|hentai|erotic|ecchi|r18|r-18|nc-17|18x|adult|sex|sexy|nude|nudity|milf|bdsm|fetish|onlyfans|camgirl|stripchat|chaturbate|missav|jable|avgle|madou|91tv|91av|se8|caoliu|t66y|sis001|porntube|spankbang|eporner|hqporner|brazzers|bangbros|naughty|playboy|penthouse|lubin776)(?:[^a-z0-9]|$)"""
        )
        // 常见日系/国产 AV 番号正则（如 SSIS-123 / IPX-456 / FC2-PPV-123456 / MD-0123 / 91CM-123）
        private val ADULT_VOD_CODE_REGEX = Regex(
            """(?i)(?:^|[^a-z0-9])(fc2[- ]?ppv[- ]?\d{5,7}|91cm[- ]?\d{2,4}|md[- ]?\d{4}|tmw[- ]?\d{3,4}|mky[- ][a-z]{2}[- ]?\d{3}|(?:ssis|ssni|sone|ipx|ipzz|mide|midv|mida|abp|abw|pred|start|stars|jul|juq|jux|roe|adn|atid|shkd|miaa|miab|pppd|pppe|ebod|ebwh|dass|cawd|hmn|venx|venu|nsfs|gvh|meyd|cjod|dasd|fsdss|sdde|sdmu|sdnm|snis|soe|blk|cead|dandy|dvaj|fpre|gdhh|hnd|hnds|jufe|kawd|kire|kmhrs|mifd|mird|mkmp|mmnd|mvsd|mxgs|nacr|ngod|nhdtb|nkkd|nsps|ofje|onez|oyc|pgd|ppsd|rctd|rki|saba|scop|sdab|shn|sora|sqte|svdvd|t28|tek|ure|urkk|vec|vrtm|wanz|waaa|ymdd|zmen)-\d{2,5})(?:[^a-z0-9]|$)"""
        )
        const val BUILTIN_CMS_DIRECT_ID = "builtin_cms_direct"

        private val organizeScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        private val _organizeState = MutableStateFlow(TvBoxOrganizeState())
        val organizeState: StateFlow<TvBoxOrganizeState> = _organizeState.asStateFlow()
        @Volatile
        private var activeOrganizeJob: Job? = null

        val BUILTIN_DIRECT_CMS_SITES = listOf(
            TvBoxSite(key = "builtin_dytt", name = "电影天堂资源", type = 1, api = "http://caiji.dyttzyapi.com/api.php/provide/vod/"),
            TvBoxSite(key = "builtin_lz", name = "量子资源", type = 1, api = "https://cj.lziapi.com/api.php/provide/vod/"),
            TvBoxSite(key = "builtin_ff", name = "非凡资源", type = 1, api = "https://cj.ffzyapi.com/api.php/provide/vod/"),
            TvBoxSite(key = "builtin_sn", name = "索尼资源", type = 1, api = "https://suoniapi.com/api.php/provide/vod/"),
            TvBoxSite(key = "builtin_bf", name = "暴风资源", type = 1, api = "https://bfzyapi.com/api.php/provide/vod/"),
            TvBoxSite(key = "builtin_wl", name = "卧龙资源", type = 1, api = "https://collect.wolongzy.cc/api.php/provide/vod/"),
            TvBoxSite(key = "builtin_js", name = "极速资源", type = 1, api = "https://jszyapi.com/api.php/provide/vod/"),
            TvBoxSite(key = "builtin_hn", name = "红牛资源", type = 1, api = "https://www.hongniuzy2.com/api.php/provide/vod/"),
            TvBoxSite(key = "builtin_gs", name = "光速资源", type = 1, api = "https://api.guangsuapi.com/api.php/provide/vod/"),
            TvBoxSite(key = "builtin_mt", name = "茅台资源", type = 1, api = "https://mtzy.me/api.php/provide/vod/")
        )

        private val EXTRA_BUILTIN_SOURCES_V4 = listOf(
            TvBoxSubscription("builtin_adult_catcr", "Adult源", "https://raw.githubusercontent.com/jabenjay/readingbook/main/adulcatcr.json", isPreset = false),
            TvBoxSubscription("builtin_avbox", "AVbox", "https://fastly.jsdelivr.net/gh/tfyt81167/TVBOX@main/AVbox.json", isPreset = false),
            TvBoxSubscription("builtin_lubin776", "lubin776", "https://fastly.jsdelivr.net/gh/lubin776/0@main/py.json", isPreset = false)
        )

        private val DEFAULT_BUILTIN_SOURCES = listOf(
            TvBoxSubscription(PRESET_FANTAIYING_ID, "饭太硬", PRESET_FANTAIYING_URL, isPreset = false),
            TvBoxSubscription(BUILTIN_CMS_DIRECT_ID, "精选直连片源", "builtin://cms_direct", isPreset = false),
            TvBoxSubscription("builtin_xc", "采集直连源 (XC)", "https://raw.githubusercontent.com/hy5528/tvbox/main/XC.json", isPreset = false),
            TvBoxSubscription("builtin_dianshi", "Qist 电视直连源", "https://raw.githubusercontent.com/qist/tvbox/master/dianshi.json", isPreset = false),
            TvBoxSubscription("builtin_zy", "采集接口大全 (zy)", "https://raw.githubusercontent.com/hd9211/Tvbox1/main/zy.json", isPreset = false),
            TvBoxSubscription("builtin_gao", "高天流云 (0821)", "https://raw.githubusercontent.com/gaotianliuyun/gao/master/0821.json", isPreset = false)
        ) + EXTRA_BUILTIN_SOURCES_V4
    }

    private fun ensureBuiltinSeeded(): List<TvBoxSubscription> {
        val raw = prefs.getString(KEY_SUBSCRIPTIONS, null).orEmpty()
        val existing = if (raw.isBlank()) emptyList() else runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val id = o.optString("id")
                    val name = o.optString("name")
                    val url = o.optString("url")
                    if (id.isNotBlank() && url.isNotBlank()) {
                        val fixedUrl = if (id == PRESET_FANTAIYING_ID && url == "http://www.饭太硬.com/tv") PRESET_FANTAIYING_URL else url
                        add(TvBoxSubscription(id = id, name = name.ifBlank { "自定义影视源" }, url = fixedUrl, isPreset = false, enabled = o.optBoolean("enabled", true)))
                    }
                }
            }
        }.getOrDefault(emptyList())

        if (!prefs.getBoolean(KEY_SEEDED_V2, false)) {
            val existingIds = existing.map { it.id }.toSet()
            val existingUrls = existing.map { normalizeDedupUrl(it.url) }.toSet()
            val merged = (DEFAULT_BUILTIN_SOURCES.filter {
                it.id !in existingIds && normalizeDedupUrl(it.url) !in existingUrls
            } + existing)
            saveCustomSubscriptions(merged)
            prefs.edit()
                .putBoolean(KEY_SEEDED_V2, true)
                .putBoolean(KEY_SEEDED_V4, true)
                .putBoolean(KEY_REMOVED_FEIMAO_V5, true)
                .apply()
            return merged
        }
        var current = existing
        var changed = false
        if (!prefs.getBoolean(KEY_SEEDED_V4, false)) {
            val existingIds = current.map { it.id }.toSet()
            val existingUrls = current.map { normalizeDedupUrl(it.url) }.toSet()
            val additions = EXTRA_BUILTIN_SOURCES_V4.filter {
                it.id !in existingIds && normalizeDedupUrl(it.url) !in existingUrls
            }
            if (additions.isNotEmpty()) {
                current = current + additions
                changed = true
            }
            prefs.edit().putBoolean(KEY_SEEDED_V4, true).apply()
        }
        if (!prefs.getBoolean(KEY_REMOVED_FEIMAO_V5, false)) {
            val cleaned = current.filterNot { it.id == "builtin_feimao" }
            if (cleaned.size != current.size) {
                current = cleaned
                changed = true
                prefs.edit().remove(KEY_CACHED_CONFIG_PREFIX + "builtin_feimao").apply()
            }
            prefs.edit().putBoolean(KEY_REMOVED_FEIMAO_V5, true).apply()
        }
        if (changed) {
            saveCustomSubscriptions(current)
        }
        return current
    }

    fun getSubscriptions(): List<TvBoxSubscription> = ensureBuiltinSeeded()

    fun getActiveSubscriptionId(): String {
        val subs = getSubscriptions().filter { it.enabled }
        val enabledSubs = subs.filter { it.enabled }
        val pool = enabledSubs.ifEmpty { subs }
        val saved = prefs.getString(KEY_ACTIVE_SUB_ID, "").orEmpty()
        return pool.firstOrNull { it.id == saved }?.id
            ?: pool.firstOrNull { it.id == "builtin_gao" }?.id
            ?: pool.firstOrNull()?.id
            ?: "builtin_gao"
    }

    fun saveSubscriptionOrder(orderedIds: List<String>) {
        val current = getSubscriptions()
        val byId = current.associateBy { it.id }
        val reordered = orderedIds.mapNotNull { byId[it] } + current.filter { it.id !in orderedIds }
        saveCustomSubscriptions(reordered)
    }

    fun setActiveSubscriptionId(id: String) {
        prefs.edit().putString(KEY_ACTIVE_SUB_ID, id).apply()
    }

    fun addSubscription(name: String, url: String): TvBoxSubscription {
        val sub = TvBoxSubscription(
            id = "sub_${UUID.randomUUID()}",
            name = name.trim().ifBlank { "自定义影视源" },
            url = url.trim(),
            isPreset = false
        )
        val all = getSubscriptions() + sub
        saveCustomSubscriptions(all)
        setActiveSubscriptionId(sub.id)
        return sub
    }

    fun updateSubscription(id: String, name: String, url: String) {
        val all = getSubscriptions().map {
            if (it.id == id) it.copy(name = name.trim().ifBlank { it.name }, url = url.trim()) else it
        }
        saveCustomSubscriptions(all)
        prefs.edit().remove(KEY_CACHED_CONFIG_PREFIX + id).apply()
    }

    fun setSubscriptionEnabled(id: String, enabled: Boolean) {
        val all = getSubscriptions().map {
            if (it.id == id) it.copy(enabled = enabled) else it
        }
        saveCustomSubscriptions(all)
        if (!enabled && prefs.getString(KEY_ACTIVE_SUB_ID, "") == id) {
            all.firstOrNull { it.enabled }?.let { setActiveSubscriptionId(it.id) }
        }
    }

    fun deleteSubscription(id: String) {
        val all = getSubscriptions().filter { it.id != id }
        saveCustomSubscriptions(all)
        prefs.edit().remove(KEY_CACHED_CONFIG_PREFIX + id).apply()
        if (getActiveSubscriptionId() == id) {
            (all.firstOrNull { it.enabled } ?: all.firstOrNull())?.let { setActiveSubscriptionId(it.id) }
        }
    }

    private fun saveCustomSubscriptions(list: List<TvBoxSubscription>) {
        val arr = JSONArray()
        list.forEach {
            arr.put(JSONObject().apply {
                put("id", it.id)
                put("name", it.name)
                put("url", it.url)
                put("enabled", it.enabled)
            })
        }
        prefs.edit().putString(KEY_SUBSCRIPTIONS, arr.toString()).apply()
    }

    data class HomeWallCache(
        val siteKey: String,
        val siteName: String,
        val selectedCategoryId: String,
        val categories: List<VodCategory>,
        val items: List<VodItem>,
        val lastRefreshDate: String,
        val isDoubanFallback: Boolean = false
    )

    fun todayDateString(): String {
        return java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.getDefault()).format(java.util.Date())
    }

    fun getCachedHomeWall(): HomeWallCache? {
        val raw = prefs.getString("tvbox_home_wall_cache", null) ?: return null
        return runCatching {
            val obj = JSONObject(raw)
            val siteKey = obj.optString("siteKey")
            if (siteKey.isBlank()) return null
            val catsArr = obj.optJSONArray("categories") ?: JSONArray()
            val cats = buildList {
                for (i in 0 until catsArr.length()) {
                    val c = catsArr.optJSONObject(i) ?: continue
                    add(VodCategory(c.optString("typeId"), c.optString("typeName")))
                }
            }
            val itemsArr = obj.optJSONArray("items") ?: JSONArray()
            val items = buildList {
                for (i in 0 until itemsArr.length()) {
                    val it = itemsArr.optJSONObject(i) ?: continue
                    add(
                        VodItem(
                            vodId = it.optString("vodId"),
                            vodName = it.optString("vodName"),
                            vodPic = it.optString("vodPic"),
                            vodRemarks = it.optString("vodRemarks"),
                            vodYear = it.optString("vodYear"),
                            vodArea = it.optString("vodArea"),
                            vodActor = it.optString("vodActor"),
                            vodContent = it.optString("vodContent"),
                            typeName = it.optString("typeName"),
                            siteKey = it.optString("siteKey"),
                            siteName = it.optString("siteName"),
                            siteApi = it.optString("siteApi")
                        )
                    )
                }
            }
            if (items.isEmpty()) return null
            HomeWallCache(
                siteKey = siteKey,
                siteName = obj.optString("siteName"),
                selectedCategoryId = obj.optString("selectedCategoryId"),
                categories = cats,
                items = items,
                lastRefreshDate = obj.optString("lastRefreshDate"),
                isDoubanFallback = obj.optBoolean("isDoubanFallback", false)
            )
        }.getOrNull()
    }

    fun saveCachedHomeWall(
        site: TvBoxSite,
        selectedCategoryId: String,
        categories: List<VodCategory>,
        items: List<VodItem>,
        isDoubanFallback: Boolean = false,
        refreshDate: String = todayDateString()
    ) {
        if (items.isEmpty()) return
        runCatching {
            val catsArr = JSONArray()
            categories.forEach { c ->
                catsArr.put(JSONObject().put("typeId", c.typeId).put("typeName", c.typeName))
            }
            val itemsArr = JSONArray()
            items.take(60).forEach { it ->
                itemsArr.put(
                    JSONObject()
                        .put("vodId", it.vodId)
                        .put("vodName", it.vodName)
                        .put("vodPic", it.vodPic)
                        .put("vodRemarks", it.vodRemarks)
                        .put("vodYear", it.vodYear)
                        .put("vodArea", it.vodArea)
                        .put("vodActor", it.vodActor)
                        .put("vodContent", it.vodContent)
                        .put("typeName", it.typeName)
                        .put("siteKey", it.siteKey)
                        .put("siteName", it.siteName)
                        .put("siteApi", it.siteApi)
                )
            }
            val root = JSONObject()
                .put("siteKey", site.key)
                .put("siteName", site.name)
                .put("selectedCategoryId", selectedCategoryId)
                .put("categories", catsArr)
                .put("items", itemsArr)
                .put("lastRefreshDate", refreshDate)
                .put("isDoubanFallback", isDoubanFallback)
            prefs.edit().putString("tvbox_home_wall_cache", root.toString()).apply()
        }
    }

    fun getSavedActiveSiteKey(): String = prefs.getString(KEY_ACTIVE_SITE_KEY, "").orEmpty()

    fun saveActiveSiteKey(key: String) {
        prefs.edit().putString(KEY_ACTIVE_SITE_KEY, key).apply()
    }

    fun getSavedSiteCategoryId(siteKey: String): String {
        if (siteKey.isBlank()) return ""
        val raw = prefs.getString("tvbox_site_category_map", null) ?: return ""
        return runCatching { JSONObject(raw).optString(siteKey, "") }.getOrDefault("")
    }

    fun saveSiteCategoryId(siteKey: String, categoryId: String) {
        if (siteKey.isBlank()) return
        runCatching {
            val raw = prefs.getString("tvbox_site_category_map", null)
            val obj = if (!raw.isNullOrBlank()) JSONObject(raw) else JSONObject()
            if (categoryId.isBlank()) obj.remove(siteKey) else obj.put(siteKey, categoryId)
            prefs.edit().putString("tvbox_site_category_map", obj.toString()).apply()
        }
    }

    fun getSavedActiveRepoUrl(): String = prefs.getString(KEY_ACTIVE_REPO_URL, "").orEmpty()

    fun saveActiveRepoUrl(url: String) {
        prefs.edit().putString(KEY_ACTIVE_REPO_URL, url).apply()
    }

    fun getSearchHistory(): List<String> {
        val raw = prefs.getString(KEY_SEARCH_HISTORY, "[]") ?: "[]"
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { arr.optString(it).trim().takeIf { s -> s.isNotEmpty() } }
        }.getOrDefault(emptyList())
    }

    fun addSearchHistory(query: String): List<String> {
        val clean = query.trim()
        if (clean.isEmpty()) return getSearchHistory()
        val updated = (listOf(clean) + getSearchHistory().filterNot { it.equals(clean, ignoreCase = true) }).take(30)
        prefs.edit().putString(KEY_SEARCH_HISTORY, JSONArray(updated).toString()).apply()
        return updated
    }

    fun removeSearchHistory(query: String): List<String> {
        val updated = getSearchHistory().filterNot { it == query }
        prefs.edit().putString(KEY_SEARCH_HISTORY, JSONArray(updated).toString()).apply()
        return updated
    }

    fun clearSearchHistory() {
        prefs.edit().remove(KEY_SEARCH_HISTORY).apply()
    }

    private fun normalizeUrlForDedupe(raw: String): String {
        val t = raw.trim().lowercase(Locale.ROOT)
        return t
            .removePrefix("https://")
            .removePrefix("http://")
            .removePrefix("www.")
            .trimEnd('/')
    }

    fun normalizeDedupUrl(raw: String): String {
        var u = raw.trim().lowercase(Locale.ROOT)
        if (u.startsWith("https://")) u = u.removePrefix("https://")
        else if (u.startsWith("http://")) u = u.removePrefix("http://")
        while (u.endsWith("/")) u = u.dropLast(1)
        return u
    }

    fun siteDedupKey(site: TvBoxSite): String {
        return if (site.isHttpDirectSupported) {
            "http|${normalizeDedupUrl(site.effectiveApi)}"
        } else {
            val apiNorm = normalizeDedupUrl(site.api)
            val extTrim = site.ext.trim()
            val extNorm = if (extTrim.startsWith("http://", ignoreCase = true) || extTrim.startsWith("https://", ignoreCase = true)) {
                normalizeDedupUrl(extTrim)
            } else {
                extTrim.take(160)
            }
            "plugin|$apiNorm|$extNorm"
        }
    }

    private fun siteDedupeSignature(site: TvBoxSite): String = siteDedupKey(site)

    suspend fun collectHttpDirectSites(
        currentSites: List<TvBoxSite>,
        forceRefreshAll: Boolean = false
    ): List<TvBoxSite> = withContext(Dispatchers.IO) {
        val result = mutableListOf<TvBoxSite>()
        val seenKeys = mutableSetOf<String>()
        currentSites.filter { it.isAnySupported && it.searchable }.forEach { s ->
            if (seenKeys.add(siteDedupeSignature(s))) result.add(s)
        }
        BUILTIN_DIRECT_CMS_SITES.forEach { s ->
            if (seenKeys.add(siteDedupeSignature(s))) result.add(s)
        }
        val blockAdult = getBlockAdultContent()
        val subs = getSubscriptions().filter { sub ->
            sub.enabled && (!blockAdult || !isAdultSubscription(sub))
        }
        val toFetchSubs = mutableListOf<TvBoxSubscription>()
        val multiRepoTargets = mutableListOf<Pair<TvBoxSubscription, TvBoxRepoEntry>>()

        for (sub in subs) {
            if (sub.id == BUILTIN_CMS_DIRECT_ID || sub.url == "builtin://cms_direct") {
                BUILTIN_DIRECT_CMS_SITES.forEach { s ->
                    if (seenKeys.add(siteDedupeSignature(s))) result.add(s)
                }
                continue
            }
            val cached = getCachedConfig(sub.id)
            if (cached != null) {
                cached.sites.filter { it.isAnySupported && it.searchable }.forEach { s ->
                    if (seenKeys.add(siteDedupeSignature(s))) result.add(s)
                }
                if (cached.repos.isNotEmpty()) {
                    cached.repos.take(10).forEach { r -> multiRepoTargets.add(sub to r) }
                }
            }
            if (forceRefreshAll || cached == null) {
                toFetchSubs.add(sub)
            }
        }

        if (toFetchSubs.isNotEmpty()) {
            val ch = Channel<Pair<TvBoxSubscription, TvBoxParsedConfig>>(Channel.UNLIMITED)
            val bg = kotlinx.coroutines.CoroutineScope(searchDispatcher)
            val jobs = toFetchSubs.map { sub ->
                bg.launch {
                    val cfg = runCatching { loadConfig(sub) }.getOrNull()
                    ch.trySend(sub to (cfg ?: TvBoxParsedConfig()))
                }
            }
            val loadedPairs = mutableListOf<Pair<TvBoxSubscription, TvBoxParsedConfig>>()
            withTimeoutOrNull(10_000L) {
                repeat(toFetchSubs.size) {
                    val pair = ch.receive()
                    if (pair.second.sites.isNotEmpty() || pair.second.repos.isNotEmpty()) {
                        loadedPairs.add(pair)
                    }
                }
            }
            jobs.forEach { it.cancel() }
            ch.close()
            for ((sub, cfg) in loadedPairs) {
                cfg.sites.filter { it.isAnySupported && it.searchable }.forEach { s ->
                    if (seenKeys.add(siteDedupeSignature(s))) result.add(s)
                }
                cfg.repos.take(10).forEach { r -> multiRepoTargets.add(sub to r) }
            }
        }

        if (multiRepoTargets.isNotEmpty()) {
            val uniqueRepos = multiRepoTargets.distinctBy { it.second.url }.take(24)
            val ch = Channel<TvBoxParsedConfig>(Channel.UNLIMITED)
            val bg = kotlinx.coroutines.CoroutineScope(searchDispatcher)
            val jobs = uniqueRepos.map { (sub, repoEntry) ->
                bg.launch {
                    val cfg = runCatching { loadConfig(sub, overrideUrl = repoEntry.url) }.getOrNull()
                    ch.trySend(cfg ?: TvBoxParsedConfig())
                }
            }
            val innerConfigs = mutableListOf<TvBoxParsedConfig>()
            withTimeoutOrNull(10_000L) {
                repeat(uniqueRepos.size) {
                    val cfg = ch.receive()
                    if (cfg.sites.isNotEmpty()) innerConfigs.add(cfg)
                }
            }
            jobs.forEach { it.cancel() }
            ch.close()
            for (cfg in innerConfigs) {
                cfg.sites.filter { it.isAnySupported && it.searchable }.forEach { s ->
                    if (seenKeys.add(siteDedupeSignature(s))) result.add(s)
                }
            }
        }
        val finalSites = result.take(2000)
        appendSearchLog("collectSites(refresh=$forceRefreshAll): subs=${subs.size}, fetched=${toFetchSubs.size}, multiRepo=${multiRepoTargets.size} -> 去重汇总=${finalSites.size}")
        finalSites
    }

    fun getBlockAdultContent(): Boolean = prefs.getBoolean(KEY_BLOCK_ADULT_CONTENT, true)

    fun setBlockAdultContent(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_BLOCK_ADULT_CONTENT, enabled).apply()
        mergedSitesCache = null
    }

    fun isAdultText(text: String): Boolean {
        if (text.isBlank()) return false
        val lower = text.lowercase()
        if (ADULT_COMMON_KEYWORDS.any { lower.contains(it) }) return true
        if (ADULT_SITE_EXTRA_KEYWORDS.any { lower.contains(it) }) return true
        return ADULT_SITE_WORD_REGEX.containsMatchIn(lower)
    }

    fun isAdultContentText(text: String): Boolean {
        if (text.isBlank()) return false
        val lower = text.lowercase()
        if (ADULT_COMMON_KEYWORDS.any { lower.contains(it) }) return true
        if (ADULT_SITE_WORD_REGEX.containsMatchIn(lower)) return true
        return ADULT_VOD_CODE_REGEX.containsMatchIn(lower)
    }

    fun isAdultCategoryName(typeName: String): Boolean {
        if (typeName.isBlank()) return false
        val lower = typeName.lowercase()
        if (ADULT_CATEGORY_KEYWORDS.any { lower.contains(it) }) return true
        return isAdultContentText(lower)
    }

    fun isAdultVodItem(item: VodItem): Boolean {
        if (isAdultCategoryName(item.typeName)) return true
        if (isAdultText("${item.siteKey} ${item.siteName} ${item.siteApi}")) return true
        val contentText = buildString {
            append(item.vodName).append(' ')
            append(item.vodRemarks).append(' ')
            if (item.vodContent.isNotBlank()) {
                append(if (item.vodContent.length > 300) item.vodContent.substring(0, 300) else item.vodContent)
            }
        }
        return isAdultContentText(contentText)
    }

    fun isAdultSite(site: TvBoxSite): Boolean {
        // 网盘影视源（如玩偶哥哥、木偶、蜡笔、闪电、二小、虎斑、至臻、欧歌等）免受 ext/categories 误杀，仅在站名明确含强成人词时拦截
        if (isCloudDrivePrioritySite(site)) {
            val n = site.name.lowercase()
            return listOf("成人", "色情", "情色", "18+", "18禁", "无码", "麻豆", "91porn", "玩偶姐姐").any { n.contains(it) } ||
                ADULT_SITE_WORD_REGEX.containsMatchIn(n)
        }
        val extSnippet = if (site.ext.length > 600) site.ext.substring(0, 600) else site.ext
        val combined = buildString {
            append(site.key).append(' ')
            append(site.name).append(' ')
            append(site.api).append(' ')
            append(site.effectiveApi).append(' ')
            append(extSnippet).append(' ')
            if (site.categories.isNotEmpty()) {
                append(site.categories.joinToString(" "))
            }
        }
        return isAdultText(combined)
    }

    fun isAdultRepo(repo: TvBoxRepoEntry): Boolean {
        return isAdultText("${repo.name} ${repo.url}")
    }

    fun isAdultSubscription(sub: TvBoxSubscription): Boolean {
        return isAdultText("${sub.id} ${sub.name} ${sub.url}")
    }

    fun hasUncommentedAdultSitesInMergedConfig(): Boolean {
        if (!getBlockAdultContent()) return false
        if (!mergedSitesFile.exists()) return false
        if (!prefs.getBoolean(KEY_ADULT_FILTER_V4, false)) return true
        val raw = runCatching { mergedSitesFile.readText(Charsets.UTF_8) }.getOrNull() ?: return false
        val loaded = runCatching {
            val type = object : TypeToken<List<TvBoxSite>>() {}.type
            gson.fromJson<List<TvBoxSite>>(stripJsonComments(raw), type).orEmpty()
        }.getOrDefault(emptyList())
        return loaded.any { isAdultSite(it) }
    }

    fun getMergedSitesConfig(): List<TvBoxSite> {
        val blockAdult = getBlockAdultContent()
        mergedSitesCache?.let { cached ->
            return if (blockAdult) cached.filterNot { isAdultSite(it) } else cached
        }
        if (!mergedSitesFile.exists()) return emptyList()
        val loaded = runCatching {
            val raw = mergedSitesFile.readText(Charsets.UTF_8)
            val sanitized = stripJsonComments(raw).trim()
            val type = object : TypeToken<List<TvBoxSite>>() {}.type
            gson.fromJson<List<TvBoxSite>>(sanitized, type).orEmpty()
        }.getOrDefault(emptyList())
        val effective = if (blockAdult) loaded.filterNot { isAdultSite(it) } else loaded
        if (effective.isNotEmpty()) mergedSitesCache = effective
        return effective
    }

    private fun saveMergedSitesConfig(
        sites: List<TvBoxSite>,
        commentedOutAdultSites: List<TvBoxSite> = emptyList()
    ) {
        val blockAdult = getBlockAdultContent()
        val activeSites: List<TvBoxSite>
        val adultToComment: List<TvBoxSite>
        if (blockAdult) {
            prefs.edit().putBoolean(KEY_ADULT_FILTER_V4, true).apply()
            val (adultFromSites, cleanSites) = sites.partition { isAdultSite(it) }
            activeSites = cleanSites
            val seenAdult = LinkedHashMap<String, TvBoxSite>()
            (commentedOutAdultSites + adultFromSites).forEach { s ->
                seenAdult.putIfAbsent(siteDedupKey(s), s)
            }
            adultToComment = seenAdult.values.toList()
        } else {
            activeSites = sites
            adultToComment = emptyList()
        }
        mergedSitesCache = activeSites
        runCatching {
            val sb = StringBuilder()
            sb.append(gson.toJson(activeSites))
            if (adultToComment.isNotEmpty()) {
                sb.append("\n// 以下成人相关站点已自动注释屏蔽 (${adultToComment.size} 站)\n")
                for (s in adultToComment) {
                    sb.append("// ").append(gson.toJson(s)).append("\n")
                }
            }
            mergedSitesFile.writeText(sb.toString(), Charsets.UTF_8)
        }
    }

    suspend fun rebuildMergedSitesConfig(
        currentSites: List<TvBoxSite> = emptyList(),
        forceRefreshAll: Boolean = false
    ): List<TvBoxSite> =
        withContext(Dispatchers.IO) {
            mergedSitesMutex.withLock {
                val merged = collectHttpDirectSites(currentSites, forceRefreshAll = forceRefreshAll)
                if (merged.isNotEmpty()) {
                    saveMergedSitesConfig(merged)
                    appendSearchLog("本地汇总去重站点库已更新: 共 ${merged.size} 个不重复站点")
                }
                merged
            }
        }

    suspend fun prewarmMergedCloudSpiders(sites: List<TvBoxSite>) {
        if (!getEnableJarSpider()) return
        val prioritized = sites
            .filter { !it.isHttpDirectSupported && !it.isXbpqOrXyq && it.isSpiderPlugin && it.searchable }
            .sortedByDescending { isCloudDrivePrioritySite(it) }
            .take(8)
        if (prioritized.isNotEmpty()) {
            spiderManager.prewarmPlugins(prioritized, "")
        }
    }


    fun startOrganizeAllSources(forceRestart: Boolean = false) {
        if (activeOrganizeJob?.isActive == true) {
            if (!forceRestart) return
            activeOrganizeJob?.cancel()
        }
        activeOrganizeJob = organizeScope.launch {
            val blockAdult = getBlockAdultContent()
            val rawAllSubs = getSubscriptions()
            val disabledSubCount = rawAllSubs.count { !it.enabled }
            val allSubs = rawAllSubs.filter { it.enabled }
            // 自建订阅（非内置）优先排序在前，按 normalizeDedupUrl(sub.url) 去重
            val prioritizedSubs = allSubs.sortedBy { if (it.isPreset) 1 else 0 }
            val uniqueSubs = mutableListOf<TvBoxSubscription>()
            val seenSubUrls = mutableSetOf<String>()
            var dupCount = 0
            for (s in prioritizedSubs) {
                val uKey = normalizeDedupUrl(s.url)
                if (uKey.isNotEmpty() && !seenSubUrls.add(uKey)) {
                    dupCount++
                } else {
                    uniqueSubs.add(s)
                }
            }
            val customCnt = uniqueSubs.count { !it.isPreset }
            val builtinCnt = uniqueSubs.count { it.isPreset }
            val logs = java.util.Collections.synchronizedList(mutableListOf<String>())
            if (disabledSubCount > 0) {
                logs.add("[已关闭] 跳过 $disabledSubCount 条已关闭的订阅源")
            }
            if (dupCount > 0) {
                logs.add("[去重] 跳过 $dupCount 条重复订阅地址")
            }

            _organizeState.value = TvBoxOrganizeState(
                isRunning = true,
                hasRun = true,
                totalSteps = uniqueSubs.size.coerceAtLeast(1),
                completedSteps = 0,
                currentLabel = "正在整理订阅源...",
                builtinSubCount = builtinCnt,
                customSubCount = customCnt,
                collectedSiteCount = 0,
                duplicateSkippedCount = dupCount,
                subLogs = logs.toList(),
                finishedAtMs = 0L
            )

            val collectedSites = mutableListOf<TvBoxSite>()
            val blockedAdultSites = mutableListOf<TvBoxSite>()
            val seenAdultKeys = mutableSetOf<String>()
            var adultBlockedCount = 0
            val seenSiteKeys = mutableSetOf<String>()
            val siteLock = Any()
            val multiRepos = mutableListOf<Pair<TvBoxSubscription, TvBoxRepoEntry>>()
            val sem = Semaphore(6)
            var doneSubs = 0
            var lastUiEmitMs = 0L

            fun appendSitesFrom(sites: List<TvBoxSite>, forceAdultSub: Boolean = false): Int {
                var added = 0
                synchronized(siteLock) {
                    for (s in sites) {
                        if (!s.isAnySupported || !s.searchable) continue
                        val k = siteDedupKey(s)
                        if (blockAdult && (forceAdultSub || isAdultSite(s))) {
                            if (seenAdultKeys.add(k)) {
                                blockedAdultSites.add(s)
                                adultBlockedCount++
                            }
                            continue
                        }
                        if (seenSiteKeys.add(k)) {
                            collectedSites.add(s)
                            added++
                        } else {
                            dupCount++
                        }
                    }
                }
                return added
            }

            // 1. 并发抓取全部去重后的订阅（20s 超时，失败回退本地缓存）
            val subJobs = uniqueSubs.map { sub ->
                organizeScope.launch {
                    val tag = if (sub.isPreset) "[内置]" else "[自建]"
                    var usedCache = false
                    var failed = false
                    val cfg = if (sub.id == BUILTIN_CMS_DIRECT_ID || sub.url == "builtin://cms_direct") {
                        TvBoxParsedConfig(sites = BUILTIN_DIRECT_CMS_SITES)
                    } else {
                        sem.withPermit {
                            val netCfg = withTimeoutOrNull(20_000L) {
                                runCatching { loadConfig(sub, filterAdult = false) }.getOrNull()
                            }
                            if (netCfg != null && (netCfg.sites.isNotEmpty() || netCfg.repos.isNotEmpty())) {
                                netCfg
                            } else {
                                val cached = getCachedConfig(sub.id, filterAdult = false)
                                if (cached != null && (cached.sites.isNotEmpty() || cached.repos.isNotEmpty())) {
                                    usedCache = true
                                    cached
                                } else {
                                    failed = true
                                    null
                                }
                            }
                        }
                    }
                    val isAdultSub = isAdultSubscription(sub)
                    val added = if (cfg != null) appendSitesFrom(cfg.sites, forceAdultSub = isAdultSub) else 0
                    if (cfg != null && cfg.repos.isNotEmpty()) {
                        synchronized(multiRepos) {
                            cfg.repos.forEach { r ->
                                if (!blockAdult || !isAdultRepo(r)) {
                                    multiRepos.add(sub to r)
                                }
                            }
                        }
                    }
                    val logLine = when {
                        failed -> "[失败] $tag ${sub.name}：拉取超时或不可用"
                        usedCache -> "$tag ${sub.name}：网络异常，已读缓存（+$added 站）"
                        cfg != null && cfg.repos.isNotEmpty() && added == 0 -> "$tag ${sub.name}：发现 ${cfg.repos.size} 条多仓子源"
                        else -> "$tag ${sub.name}：已整理（+$added 站）"
                    }
                    logs.add(logLine)
                    synchronized(siteLock) {
                        doneSubs++
                        val nowMs = System.currentTimeMillis()
                        if (nowMs - lastUiEmitMs >= 900L || doneSubs >= uniqueSubs.size) {
                            lastUiEmitMs = nowMs
                            _organizeState.value = _organizeState.value.copy(
                                completedSteps = doneSubs,
                                currentLabel = "${sub.name}（已完成 $doneSubs/${uniqueSubs.size}）",
                                collectedSiteCount = collectedSites.size,
                                duplicateSkippedCount = dupCount,
                                subLogs = logs.takeLast(80)
                            )
                        }
                    }
                }
            }
            subJobs.forEach { it.join() }

            // 2. 并发拉取多仓子源（上限 100）
            val uniqueChildRepos = synchronized(multiRepos) {
                val seenRepoUrls = mutableSetOf<String>()
                multiRepos.filter { seenRepoUrls.add(normalizeDedupUrl(it.second.url)) }.take(100)
            }
            if (uniqueChildRepos.isNotEmpty()) {
                val totalWithRepos = uniqueSubs.size + uniqueChildRepos.size
                _organizeState.value = _organizeState.value.copy(
                    totalSteps = totalWithRepos,
                    currentLabel = "正在整理 ${uniqueChildRepos.size} 个多仓子源..."
                )
                val repoJobs = uniqueChildRepos.map { (parentSub, repoEntry) ->
                    organizeScope.launch {
                        val cfg = sem.withPermit {
                            withTimeoutOrNull(20_000L) {
                                runCatching { loadConfig(parentSub, overrideUrl = repoEntry.url, filterAdult = false) }.getOrNull()
                            }
                        }
                        val added = if (cfg != null) appendSitesFrom(cfg.sites, forceAdultSub = isAdultSubscription(parentSub) || isAdultRepo(repoEntry)) else 0
                        if (cfg == null) {
                            logs.add("[失败] [子仓] ${repoEntry.name}：拉取超时或解析失败")
                        } else {
                            logs.add("[子仓] ${repoEntry.name}：+$added 站")
                        }
                        synchronized(siteLock) {
                            doneSubs++
                            val nowMs = System.currentTimeMillis()
                            if (nowMs - lastUiEmitMs >= 900L || doneSubs >= totalWithRepos) {
                                lastUiEmitMs = nowMs
                                _organizeState.value = _organizeState.value.copy(
                                    completedSteps = doneSubs,
                                    currentLabel = "子仓 ${repoEntry.name}（$doneSubs/$totalWithRepos）",
                                    collectedSiteCount = collectedSites.size,
                                    duplicateSkippedCount = dupCount,
                                    subLogs = logs.takeLast(80)
                                )
                            }
                        }
                    }
                }
                repoJobs.forEach { it.join() }
            }

            val finalSites = collectedSites.take(2000)
            if (blockAdult && adultBlockedCount > 0) {
                logs.add("[成人屏蔽] 已在配置中注释屏蔽 $adultBlockedCount 个成人相关站点")
            }
            if (finalSites.isNotEmpty() || blockedAdultSites.isNotEmpty()) {
                mergedSitesMutex.withLock {
                    saveMergedSitesConfig(finalSites, blockedAdultSites)
                }
            }
            val adultSummary = if (blockAdult && adultBlockedCount > 0) "，已注释成人 $adultBlockedCount 站" else ""
            appendSearchLog("整理全部源完成: 内置=$builtinCnt, 自建=$customCnt, 保留=${finalSites.size}站, 已去重=$dupCount$adultSummary")
            _organizeState.value = _organizeState.value.copy(
                isRunning = false,
                hasRun = true,
                totalSteps = _organizeState.value.totalSteps.coerceAtLeast(doneSubs),
                completedSteps = _organizeState.value.totalSteps.coerceAtLeast(doneSubs),
                currentLabel = "整理完成：共保留 ${finalSites.size} 站（已去重 $dupCount$adultSummary）",
                collectedSiteCount = finalSites.size,
                duplicateSkippedCount = dupCount,
                subLogs = logs.toList(),
                finishedAtMs = System.currentTimeMillis()
            )
            // 按需懒加载插件，避免整理完成后在后台拉起 spider.jar 造成主线程卡顿与第三方弹窗
        }
    }

    suspend fun refreshSingleSubscription(sub: TvBoxSubscription): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val cfg = if (sub.id == BUILTIN_CMS_DIRECT_ID || sub.url == "builtin://cms_direct") {
                TvBoxParsedConfig(sites = BUILTIN_DIRECT_CMS_SITES)
            } else {
                withTimeoutOrNull(20_000L) { loadConfig(sub) }
                    ?: throw IllegalStateException("拉取订阅超时或失败")
            }
            val subSites = mutableListOf<TvBoxSite>()
            subSites.addAll(cfg.sites.filter { it.isAnySupported && it.searchable })
            if (cfg.repos.isNotEmpty()) {
                val childRepos = cfg.repos.distinctBy { normalizeDedupUrl(it.url) }.take(24)
                val sem = Semaphore(6)
                coroutineScope {
                    val jobs = childRepos.map { r ->
                        async {
                            sem.withPermit {
                                withTimeoutOrNull(15_000L) {
                                    runCatching { loadConfig(sub, overrideUrl = r.url) }.getOrNull()
                                }.let { it?.sites.orEmpty() }
                            }
                        }
                    }
                    jobs.awaitAll().forEach { list ->
                        subSites.addAll(list.filter { it.isAnySupported && it.searchable })
                    }
                }
            }
            mergedSitesMutex.withLock {
                val existing = getMergedSitesConfig()
                val combined = ArrayList<TvBoxSite>(subSites.size + existing.size)
                val seen = HashSet<String>(subSites.size + existing.size)
                for (s in subSites) {
                    if (seen.add(siteDedupKey(s))) combined.add(s)
                }
                for (s in existing) {
                    if (seen.add(siteDedupKey(s))) combined.add(s)
                }
                saveMergedSitesConfig(combined.take(2000))
            }
            subSites.distinctBy { siteDedupKey(it) }.size
        }
    }

    suspend fun getSearchableMergedSites(currentSites: List<TvBoxSite> = emptyList()): List<TvBoxSite> =
        withContext(Dispatchers.IO) {
            val local = getMergedSitesConfig()
            if (local.isEmpty()) {
                return@withContext rebuildMergedSitesConfig(currentSites)
            }
            if (currentSites.isEmpty()) return@withContext local
            val seen = HashSet<String>(local.size + currentSites.size)
            val combined = ArrayList<TvBoxSite>(local.size + currentSites.size)
            val blockAdult = getBlockAdultContent()
            currentSites.filter { it.isAnySupported && it.searchable && (!blockAdult || !isAdultSite(it)) }.forEach { s ->
                if (seen.add(siteDedupeSignature(s))) combined.add(s)
            }
            local.forEach { s ->
                if (seen.add(siteDedupeSignature(s))) combined.add(s)
            }
            combined
        }

    fun getCachedConfig(subId: String, filterAdult: Boolean = getBlockAdultContent()): TvBoxParsedConfig? {
        val raw = prefs.getString(KEY_CACHED_CONFIG_PREFIX + subId, null) ?: return null
        val base = prefs.getString(KEY_CACHED_CONFIG_BASE_PREFIX + subId, null)
            ?: getSubscriptions().firstOrNull { it.id == subId }?.url.orEmpty()
        return runCatching { parseTvBoxJson(raw, base, filterAdult = filterAdult) }.getOrNull()
    }

    suspend fun loadConfig(
        sub: TvBoxSubscription,
        overrideUrl: String? = null,
        filterAdult: Boolean = getBlockAdultContent()
    ): TvBoxParsedConfig {
        val targetUrl = overrideUrl?.trim()?.takeIf { it.isNotBlank() } ?: sub.url
        if (targetUrl == "builtin://cms_direct" || (overrideUrl == null && sub.id == BUILTIN_CMS_DIRECT_ID && sub.url == "builtin://cms_direct")) {
            return TvBoxParsedConfig(sites = BUILTIN_DIRECT_CMS_SITES)
        }
        val candidates = when {
            overrideUrl == null && sub.id == PRESET_FANTAIYING_ID && sub.url == PRESET_FANTAIYING_URL -> FANTAIYING_FALLBACK_URLS
            overrideUrl == null && (sub.id == "builtin_feimao" || targetUrl.contains("肥猫") || targetUrl.contains("xn--z7x900a")) -> FEIMAO_FALLBACK_URLS
            else -> GitHubMirrorHelper.buildFallbackMirrorUrls(targetUrl) + targetUrl
        }

        var lastError: Throwable? = null
        for (candidate in candidates) {
            val res = runCatching {
                val rawBytes = httpGetBytes(candidate)
                val jsonText = decodeTvBoxConfig(rawBytes)
                val parsed = parseTvBoxJson(jsonText, candidate, filterAdult = filterAdult)
                if (parsed.sites.isEmpty() && parsed.repos.isEmpty()) {
                    throw IllegalStateException("配置中未找到有效站点或仓库")
                }
                if (overrideUrl == null) {
                    prefs.edit()
                        .putString(KEY_CACHED_CONFIG_PREFIX + sub.id, jsonText)
                        .putString(KEY_CACHED_CONFIG_BASE_PREFIX + sub.id, candidate)
                        .apply()
                }
                parsed
            }
            if (res.isSuccess) return res.getOrThrow()
            lastError = res.exceptionOrNull()
        }
        throw lastError ?: IllegalStateException("加载影视源配置失败")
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

    private suspend fun httpGetBytes(
        rawUrl: String,
        connectTimeoutMs: Int = 8_000,
        readTimeoutMs: Int = 12_000,
        allowSchemeFallback: Boolean = true
    ): ByteArray = withContext(Dispatchers.IO) {
        val primary = normalizeIdnUrl(rawUrl)
        if (GitHubMirrorHelper.isGitHubResourceUrl(primary) && GitHubMirrorHelper.isEnabled(appContext)) {
            var lastErr: Exception? = null
            val fastConnect = connectTimeoutMs.coerceAtMost(3_500)
            val fastRead = readTimeoutMs.coerceAtMost(5_500)
            for (cand in GitHubMirrorHelper.buildCandidateUrls(appContext, primary)) {
                try {
                    return@withContext httpGetBytesOnce(cand, fastConnect, fastRead)
                } catch (e: Exception) {
                    lastErr = e
                }
            }
            if (lastErr != null) throw lastErr
        }
        try {
            httpGetBytesOnce(primary, connectTimeoutMs, readTimeoutMs)
        } catch (e: Exception) {
            if (!allowSchemeFallback) throw e
            val alt = when {
                primary.startsWith("http://", ignoreCase = true) -> "https://" + primary.substring(7)
                primary.startsWith("https://", ignoreCase = true) -> "http://" + primary.substring(8)
                else -> null
            }
            if (alt != null) {
                runCatching { httpGetBytesOnce(alt, connectTimeoutMs, readTimeoutMs) }.getOrElse { throw e }
            } else {
                throw e
            }
        }
    }

    private fun httpGetBytesWithUa(
        rawUrl: String,
        connectTimeoutMs: Int,
        readTimeoutMs: Int,
        userAgent: String
    ): Pair<Int, ByteArray?> {
        var current = normalizeIdnUrl(rawUrl)
        var redirects = 0
        while (redirects < 5) {
            val conn = (URL(current).openConnection() as HttpURLConnection).apply {
                if (this is javax.net.ssl.HttpsURLConnection) {
                    tvBoxSslSocketFactory?.let { sslSocketFactory = it }
                    hostnameVerifier = tvBoxHostnameVerifier
                }
                requestMethod = "GET"
                instanceFollowRedirects = false
                connectTimeout = connectTimeoutMs
                readTimeout = readTimeoutMs
                setRequestProperty("User-Agent", userAgent)
                setRequestProperty("Accept", "*/*")
            }
            try {
                val code = conn.responseCode
                if (code in 300..399) {
                    val loc = conn.getHeaderField("Location")?.trim()
                    if (!loc.isNullOrBlank()) {
                        current = normalizeIdnUrl(URL(URL(current), loc).toString())
                        redirects++
                        continue
                    }
                }
                if (code !in 200..299) {
                    return code to null
                }
                return code to conn.inputStream.use { it.readBytes() }
            } finally {
                conn.disconnect()
            }
        }
        throw IllegalStateException("重定向次数过多")
    }

    private fun httpGetBytesOnce(
        rawUrl: String,
        connectTimeoutMs: Int,
        readTimeoutMs: Int
    ): ByteArray {
        val (code1, bytes1) = httpGetBytesWithUa(rawUrl, connectTimeoutMs, readTimeoutMs, "okhttp/3.12.11")
        if (bytes1 != null) return bytes1
        if (code1 == 403 || code1 == 404) {
            val (code2, bytes2) = httpGetBytesWithUa(
                rawUrl,
                connectTimeoutMs,
                readTimeoutMs,
                "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Mobile Safari/537.36"
            )
            if (bytes2 != null) return bytes2
            throw IllegalStateException("HTTP $code2")
        }
        throw IllegalStateException("HTTP $code1")
    }

    private suspend fun httpGetText(
        rawUrl: String,
        connectTimeoutMs: Int = 8_000,
        readTimeoutMs: Int = 12_000,
        allowSchemeFallback: Boolean = true
    ): String {
        val bytes = httpGetBytes(rawUrl, connectTimeoutMs, readTimeoutMs, allowSchemeFallback)
        val utf8 = bytes.toString(Charsets.UTF_8)
        val text = if (utf8.count { it == '\uFFFD' } > (utf8.length / 40).coerceAtLeast(2)) {
            runCatching { String(bytes, java.nio.charset.Charset.forName("GB18030")) }.getOrDefault(utf8)
        } else {
            utf8
        }
        return text.trimStart('\uFEFF')
    }

    /**
     * 解码 TVBox 配置文件：
     * 1. 纯 JSON（支持 // 与 /* */ 注释）
     * 2. ** + Base64（含图片隐写尾部追加 **Base64）
     * 3. 2423...2324 Hex AES-128-CBC
     */
    private fun decodeTvBoxConfig(bytes: ByteArray): String {
        val rawStr = bytes.toString(Charsets.UTF_8).trimStart('\uFEFF').trim()
        // 1. 直接就是 JSON
        val cleaned = stripJsonComments(rawStr).trim()
        if (cleaned.startsWith("{") && runCatching { JSONObject(cleaned) }.isSuccess) {
            return cleaned
        }

        // 2. 包含 **Base64（可能在开头或图片字节末尾）
        val markerIdx = rawStr.indexOf("**")
        if (markerIdx >= 0) {
            val b64 = rawStr.substring(markerIdx + 2).trim()
            val decoded = runCatching {
                String(Base64.decode(b64, Base64.DEFAULT), Charsets.UTF_8)
            }.getOrNull()
            if (!decoded.isNullOrBlank()) {
                val inner = stripJsonComments(decoded).trim()
                if (inner.startsWith("{")) return inner
            }
        }

        // 3. 2423...2324 TVBox AES-CBC Hex 加密 (支持 26/32 位等不同长度 IV 后缀)
        val cleanHexStr = rawStr.replace(Regex("\\s+"), "")
        if (cleanHexStr.startsWith("2423", ignoreCase = true)) {
            val endKeyIdx = cleanHexStr.indexOf("2324", startIndex = 4, ignoreCase = true)
            if (endKeyIdx > 4 && cleanHexStr.length > endKeyIdx + 36) {
                val keyHex = cleanHexStr.substring(4, endKeyIdx)
                val bodyHex = cleanHexStr.substring(endKeyIdx + 4)
                val mod32 = bodyHex.length % 32
                val ivHexLens = listOf(if (mod32 == 0) 32 else mod32, 32, 26).filter { it in 2 until bodyHex.length }.distinct()
                val rawKeyStr = runCatching { String(hexToBytes(keyHex), Charsets.UTF_8) }.getOrNull().orEmpty()
                for (ivHexLen in ivHexLens) {
                    val ivHex = bodyHex.takeLast(ivHexLen)
                    val cipherHex = bodyHex.dropLast(ivHexLen)
                    if (cipherHex.length % 32 != 0) continue
                    val rawIvStr = runCatching { String(hexToBytes(ivHex), Charsets.UTF_8) }.getOrNull().orEmpty()
                    for (padChar in listOf('0', '\u0000')) {
                        val decrypted = runCatching {
                            val keyBytes = rawKeyStr.padEnd(16, padChar).take(16).toByteArray(Charsets.UTF_8)
                            val ivBytes = rawIvStr.padEnd(16, padChar).take(16).toByteArray(Charsets.UTF_8)
                            val cipher = Cipher.getInstance("AES/CBC/PKCS5Padding")
                            cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(keyBytes, "AES"), IvParameterSpec(ivBytes))
                            String(cipher.doFinal(hexToBytes(cipherHex)), Charsets.UTF_8)
                        }.getOrNull()
                        if (!decrypted.isNullOrBlank()) {
                            val inner = stripJsonComments(decrypted).trimStart('\uFEFF').trim()
                            if (inner.startsWith("{")) return inner
                        }
                    }
                }
            }
        }

        // 4. 尝试整体 Base64
        val wholeB64 = runCatching {
            String(Base64.decode(rawStr, Base64.DEFAULT), Charsets.UTF_8)
        }.getOrNull()
        if (!wholeB64.isNullOrBlank()) {
            val inner = stripJsonComments(wholeB64).trim()
            if (inner.startsWith("{")) return inner
        }

        return cleaned
    }

    private fun hexToBytes(hex: String): ByteArray {
        val clean = hex.trim()
        val len = clean.length / 2
        val out = ByteArray(len)
        for (i in 0 until len) {
            out[i] = clean.substring(i * 2, i * 2 + 2).toInt(16).toByte()
        }
        return out
    }

    private fun stripJsonComments(input: String): String {
        val sb = StringBuilder(input.length)
        var i = 0
        var inString = false
        var escape = false
        while (i < input.length) {
            val c = input[i]
            if (inString) {
                if (escape) {
                    sb.append(c)
                    escape = false
                } else if (c == '\\') {
                    sb.append(c)
                    escape = true
                } else if (c == '"') {
                    sb.append(c)
                    inString = false
                } else if (c == '\n') {
                    sb.append("\\n")
                } else if (c == '\r') {
                    sb.append("\\r")
                } else if (c == '\t') {
                    sb.append("\\t")
                } else if (c.code < 0x20) {
                    // 跳过未转义的控制字符
                } else {
                    sb.append(c)
                }
                i++
                continue
            }
            if (c == '"') {
                inString = true
                sb.append(c)
                i++
                continue
            }
            if (c == '/' && i + 1 < input.length) {
                val next = input[i + 1]
                if (next == '/') {
                    i += 2
                    while (i < input.length && input[i] != '\n') i++
                    continue
                }
                if (next == '*') {
                    i += 2
                    while (i + 1 < input.length && !(input[i] == '*' && input[i + 1] == '/')) i++
                    i += 2
                    continue
                }
            }
            if (c == ',') {
                var j = i + 1
                while (j < input.length && (input[j] == ' ' || input[j] == '\t' || input[j] == '\n' || input[j] == '\r')) {
                    j++
                }
                if (j < input.length && (input[j] == '}' || input[j] == ']')) {
                    i++
                    continue
                }
            }
            sb.append(c)
            i++
        }
        return sb.toString()
    }

    private fun resolveConfigRelativeUrl(baseUrl: String, rawSpec: String): String {
        val t = rawSpec.trim()
        if (t.isEmpty() || baseUrl.isBlank()) return t
        if (t.startsWith("http://", ignoreCase = true) ||
            t.startsWith("https://", ignoreCase = true) ||
            t.startsWith("assets://", ignoreCase = true) ||
            t.startsWith("file://", ignoreCase = true) ||
            t.startsWith("{") || t.startsWith("[")
        ) {
            return t
        }
        val semiIdx = t.indexOf(';')
        val pathPart = if (semiIdx >= 0) t.substring(0, semiIdx).trim() else t
        val suffixPart = if (semiIdx >= 0) t.substring(semiIdx) else ""
        if (pathPart.contains(" ") || pathPart.contains("\n")) return t
        val normalizedBase = normalizeIdnUrl(baseUrl)
        val resolved = runCatching {
            if (normalizedBase.startsWith("http://", ignoreCase = true) || normalizedBase.startsWith("https://", ignoreCase = true)) {
                normalizeIdnUrl(URI(normalizedBase).resolve(pathPart).toString())
            } else normalizeIdnUrl(pathPart)
        }.getOrDefault(normalizeIdnUrl(pathPart))
        return resolved + suffixPart
    }

    private fun parseTvBoxJson(jsonText: String, baseUrl: String = "", filterAdult: Boolean = getBlockAdultContent()): TvBoxParsedConfig {
        var sanitized = stripJsonComments(jsonText).trim()
        if (!sanitized.startsWith("{")) {
            val firstBrace = sanitized.indexOf('{')
            val lastBrace = sanitized.lastIndexOf('}')
            if (firstBrace >= 0 && lastBrace > firstBrace) {
                sanitized = sanitized.substring(firstBrace, lastBrace + 1)
            }
        }
        val obj = JSONObject(sanitized)
        val repos = mutableListOf<TvBoxRepoEntry>()
        val urlsArr = obj.optJSONArray("urls") ?: obj.optJSONArray("storeHouse")
        if (urlsArr != null) {
            for (i in 0 until urlsArr.length()) {
                val uo = urlsArr.optJSONObject(i) ?: continue
                val u = uo.optString("url").ifBlank { uo.optString("sourceUrl") }.trim()
                val n = uo.optString("name").ifBlank { uo.optString("sourceName") }.trim().ifBlank { "线路 ${i + 1}" }
                if (u.isNotBlank()) repos.add(TvBoxRepoEntry(name = n, url = u))
            }
        }

        val sites = mutableListOf<TvBoxSite>()
        val sitesArr = obj.optJSONArray("sites")
        if (sitesArr != null) {
            for (i in 0 until sitesArr.length()) {
                val so = sitesArr.optJSONObject(i) ?: continue
                val key = so.optString("key").trim()
                val name = so.optString("name").trim().ifBlank { key }
                val type = so.optInt("type", 0)
                val api = so.optString("api").trim()
                if (key.isBlank() && api.isBlank()) continue
                val cats = mutableListOf<String>()
                so.optJSONArray("categories")?.let { ca ->
                    for (j in 0 until ca.length()) {
                        ca.optString(j).takeIf { it.isNotBlank() }?.let { cats.add(it) }
                    }
                }
                val rawExtStr = when (val extVal = so.opt("ext")) {
                    is String -> extVal
                    is JSONObject -> extVal.toString()
                    else -> ""
                }
                val extStr = if (rawExtStr.trim().startsWith("./") || rawExtStr.trim().startsWith("../") ||
                    (rawExtStr.trim().startsWith("/") && !rawExtStr.trim().startsWith("//"))
                ) {
                    resolveConfigRelativeUrl(baseUrl, rawExtStr)
                } else rawExtStr
                val rawJar = so.optString("jar").trim()
                val jar = if (rawJar.isNotBlank()) resolveConfigRelativeUrl(baseUrl, rawJar) else ""
                val siteKey = key.ifBlank { "site_$i" }
                sites.add(
                    TvBoxSite(
                        key = siteKey,
                        name = name,
                        type = type,
                        api = api,
                        searchable = so.optInt("searchable", 1) != 0,
                        quickSearch = so.optInt("quickSearch", 1) != 0,
                        filterable = so.optInt("filterable", 0) != 0,
                        ext = extStr,
                        playUrl = so.optString("playUrl").trim(),
                        categories = cats,
                        jar = jar
                    )
                )
            }
        }

        val parses = mutableListOf<TvBoxParse>()
        val parsesArr = obj.optJSONArray("parses")
        if (parsesArr != null) {
            for (i in 0 until parsesArr.length()) {
                val po = parsesArr.optJSONObject(i) ?: continue
                val name = po.optString("name").trim().ifBlank { "解析 ${i + 1}" }
                val type = po.optInt("type", 0)
                val url = po.optString("url").trim()
                if (url.isNotBlank()) parses.add(TvBoxParse(name = name, type = type, url = url))
            }
        }

        val lives = mutableListOf<TvBoxLive>()
        val livesArr = obj.optJSONArray("lives")
        if (livesArr != null) {
            for (i in 0 until livesArr.length()) {
                val lo = livesArr.optJSONObject(i) ?: continue
                val name = lo.optString("name").trim().ifBlank { "直播 ${i + 1}" }
                val url = lo.optString("url").trim()
                if (url.isNotBlank()) lives.add(TvBoxLive(name = name, url = url))
            }
        }

        val rawSpider = obj.optString("spider").trim()
        val spider = if (rawSpider.isNotBlank()) resolveConfigRelativeUrl(baseUrl, rawSpider) else ""
        val resolvedSites = if (spider.isNotBlank()) {
            sites.map { s ->
                val effectiveJar = s.jar.ifBlank { spider }
                if (effectiveJar.isNotBlank()) siteSpiderJarMap[s.key] = effectiveJar
                if (s.jar.isBlank()) s.copy(jar = effectiveJar) else s
            }
        } else {
            sites.forEach { s ->
                if (s.jar.isNotBlank()) siteSpiderJarMap[s.key] = s.jar
            }
            sites
        }
        val effectiveRepos = if (filterAdult) repos.filterNot { isAdultRepo(it) } else repos
        val effectiveSites = if (filterAdult) resolvedSites.filterNot { isAdultSite(it) } else resolvedSites
        return TvBoxParsedConfig(
            repos = effectiveRepos,
            sites = effectiveSites,
            parses = parses,
            lives = lives,
            wallpaper = obj.optString("wallpaper").trim(),
            spider = spider
        )
    }

    // ==================== 站点点播数据拉取 ====================

    suspend fun fetchHomeAndCategories(
        site: TvBoxSite,
        fastTimeout: Boolean = false
    ): Pair<List<VodCategory>, List<VodItem>> {
        if (!site.isHttpDirectSupported) {
            if (site.isAnySupported && (site.isXbpqOrXyq || site.isPythonSpider || site.isJsSpider || getEnableJarSpider())) {
                val jarUrl = if (getEnableJarSpider()) site.jar.ifBlank { siteSpiderJarMap[site.key].orEmpty() } else ""
                val res = spiderManager.homeContent(site, jarUrl)
                if (res != null) {
                    if (!getBlockAdultContent()) return res
                    val safeCats = res.first.filterNot { isAdultCategoryName(it.typeName) }
                    val safeItems = res.second.filterNot { isAdultVodItem(it) }
                    return safeCats to safeItems
                }
            }
            throw IllegalStateException("站点「${site.name}」插件加载失败或暂不支持当前规则 (type=${site.type})")
        }
        val blockAdult = getBlockAdultContent()
        val cMs = if (fastTimeout) 3_000 else 8_000
        val rMs = if (fastTimeout) 4_000 else 12_000
        val base = site.effectiveApi.trim()
        val listUrl = appendQuery(base, "ac=list")
        val detailUrl = appendQuery(base, "ac=detail&pg=1")

        val listRaw = runCatching { httpGetText(listUrl, cMs, rMs) }.getOrNull().orEmpty()
        val rawCategories = parseCategories(listRaw)
        val categories = if (blockAdult) rawCategories.filterNot { isAdultCategoryName(it.typeName) } else rawCategories
        val listItems = parseVodList(listRaw, site)

        val detailRaw = runCatching { httpGetText(detailUrl, cMs, rMs) }.getOrNull().orEmpty()
        val rawItems = parseVodList(detailRaw, site).ifEmpty { listItems }
        val items = if (blockAdult) rawItems.filterNot { isAdultVodItem(it) } else rawItems
        return categories to items
    }

    suspend fun fetchCategoryPage(site: TvBoxSite, typeId: String, page: Int): List<VodItem> {
        val blockAdult = getBlockAdultContent()
        if (blockAdult && isAdultSite(site)) return emptyList()
        if (!site.isHttpDirectSupported) {
            if (site.isAnySupported && (site.isXbpqOrXyq || site.isPythonSpider || site.isJsSpider || getEnableJarSpider())) {
                val jarUrl = if (getEnableJarSpider()) site.jar.ifBlank { siteSpiderJarMap[site.key].orEmpty() } else ""
                val rawItems = spiderManager.categoryContent(site, jarUrl, typeId, page).orEmpty()
                return if (blockAdult) rawItems.filterNot { isAdultVodItem(it) } else rawItems
            }
            return emptyList()
        }
        val q = if (typeId.isBlank()) "ac=detail&pg=$page" else "ac=detail&t=${URLEncoder.encode(typeId, "UTF-8")}&pg=$page"
        val raw = runCatching { httpGetText(appendQuery(site.effectiveApi, q)) }.getOrNull().orEmpty()
        val items = parseVodList(raw, site).let { if (blockAdult) it.filterNot { v -> isAdultVodItem(v) } else it }
        if (items.isNotEmpty()) return items
        val fallbackQ = if (typeId.isBlank()) "ac=videolist&pg=$page" else "ac=videolist&t=${URLEncoder.encode(typeId, "UTF-8")}&pg=$page"
        val fallbackRaw = runCatching { httpGetText(appendQuery(site.effectiveApi, fallbackQ)) }.getOrNull().orEmpty()
        return parseVodList(fallbackRaw, site).let { if (blockAdult) it.filterNot { v -> isAdultVodItem(v) } else it }
    }


    fun getSearchThreads(): Int =
        prefs.getInt("tvbox_search_threads", 16).coerceIn(1, 64)

    fun setSearchThreads(threads: Int) {
        prefs.edit().putInt("tvbox_search_threads", threads.coerceIn(1, 64)).apply()
    }

    fun getDownloadThreads(): Int =
        prefs.getInt("tvbox_download_threads", 8).coerceIn(1, 16)

    fun setDownloadThreads(threads: Int) {
        prefs.edit().putInt("tvbox_download_threads", threads.coerceIn(1, 16)).apply()
    }

    fun getShowDownloadedInGallery(): Boolean =
        prefs.getBoolean("tvbox_show_in_gallery", false)

    fun setShowDownloadedInGallery(show: Boolean) {
        prefs.edit().putBoolean("tvbox_show_in_gallery", show).apply()
    }

    fun getEnableJarSpider(): Boolean =
        prefs.getBoolean("tvbox_enable_jar_spider", true)

    fun setEnableJarSpider(enabled: Boolean) {
        prefs.edit().putBoolean("tvbox_enable_jar_spider", enabled).apply()
    }

    private fun chineseNumberToArabic(raw: String): String {
        val digits = mapOf(
            '零' to 0, '一' to 1, '二' to 2, '两' to 2, '三' to 3, '四' to 4,
            '五' to 5, '六' to 6, '七' to 7, '八' to 8, '九' to 9
        )
        val s = raw.trim()
        if (s.isEmpty()) return s
        if (s.all { it.isDigit() }) return s.trimStart('0').ifEmpty { "0" }
        var total = 0
        var current = 0
        for (ch in s) {
            when (ch) {
                '十' -> {
                    total += (if (current == 0) 1 else current) * 10
                    current = 0
                }
                '百' -> {
                    total += (if (current == 0) 1 else current) * 100
                    current = 0
                }
                else -> {
                    val d = digits[ch] ?: return s
                    current = d
                }
            }
        }
        val num = total + current
        return if (num > 0) num.toString() else s
    }

    private fun chineseSeasonDigitsToArabic(text: String): String {
        // 统一“第X季/部/辑/集/期/话/回/篇/章/幕/弹/卷/节/场”、S01/Season 1、EP01 等写法，避免中文/数字差异互相误杀
        var s = text
        s = Regex("第([一二两三四五六七八九十百零\\d]{1,4})[季部辑集期话回篇章幕弹卷节场]").replace(s) { m ->
            chineseNumberToArabic(m.groupValues[1])
        }
        s = Regex("(?:season\\s*|(?<![a-z0-9])s)0*(\\d{1,2})(?![a-z0-9])").replace(s) { m ->
            m.groupValues[1]
        }
        s = Regex("(?<![a-z0-9])ep?0*(\\d{1,3})(?![a-z0-9])").replace(s) { m ->
            m.groupValues[1]
        }
        return s
    }

    private fun extractBaseSearchKeyword(raw: String): String {
        val t = raw.trim()
        if (t.isEmpty()) return ""
        var cur = t
        val trailingPatterns = listOf(
            Regex("[\\s\\u3000]*第[一二两三四五六七八九十百零0-9]+[季部辑集期话回篇章幕弹卷节场].*$"),
            Regex("[\\s\\u3000]+(?:season|s)\\s*0*\\d{1,2}(?:[\\s\\u3000].*)?$", RegexOption.IGNORE_CASE),
            Regex("[\\s\\u3000]+(?:ep?|vol\\.?|part)\\s*0*\\d{1,3}(?:[\\s\\u3000].*)?$", RegexOption.IGNORE_CASE),
            Regex("[\\s\\u3000]*(?:全\\d+[集期话]?|更新至\\d+[集期话]?|完结|先导片?|加更版?|花絮|纯享版?|纯净版?|未删减版?|抢先版?|彩蛋版?|番外篇?).*$"),
            Regex("[\\s\\u3000]+(?:19|20)\\d{2}$"),
            Regex("(?<![\\d])(?:\\s+|(?<=[\\u4e00-\\u9fa5]))0*([1-9]\\d?)$")
        )
        repeat(3) {
            var changed = false
            for (re in trailingPatterns) {
                val next = cur.replace(re, "").trim()
                if (next.length >= 2 && next != cur) {
                    cur = next
                    changed = true
                }
            }
            if (!changed) return@repeat
        }
        return if (cur.length >= 2 && cur != t) cur else ""
    }

    private fun buildSearchFallbackKeywords(raw: String): List<String> {
        val primary = raw.trim()
        if (primary.isEmpty()) return emptyList()
        val out = LinkedHashSet<String>()
        // 若同时包含“第X季”和“第Y集/期”等后缀，先尝试仅去掉集/期/加更后缀，保留季数再搜一次
        val withoutEp = primary
            .replace(Regex("[\\s\\u3000]*第[一二两三四五六七八九十百零0-9]+[集期话回节场].*$"), "")
            .replace(Regex("[\\s\\u3000]+ep?\\s*0*\\d{1,3}(?:[\\s\\u3000].*)?$", RegexOption.IGNORE_CASE), "")
            .replace(Regex("[\\s\\u3000]*(?:先导片?|加更版?|花絮|纯享版?|纯净版?|未删减版?|抢先版?|彩蛋版?|番外篇?).*$"), "")
            .trim()
        if (withoutEp.length >= 2 && withoutEp != primary) out.add(withoutEp)
        val base = extractBaseSearchKeyword(primary)
        if (base.isNotBlank() && base != primary) out.add(base)
        if (out.isEmpty()) {
            val compact = primary.replace(Regex("[\\s\\u3000]+"), "")
            if (compact.length >= 2 && compact != primary) out.add(compact)
        }
        return out.toList().take(2)
    }

    private fun normalizeSearchText(text: String): String {
        return chineseSeasonDigitsToArabic(text.lowercase(Locale.ROOT))
            .replace(Regex("[\\s\\p{P}\\p{S}]"), "")
    }

    private fun scoreSearchRelevance(item: VodItem, normKw: String): Int {
        if (normKw.isEmpty()) return 1
        val normTitle = normalizeSearchText(item.vodName)
        if (normTitle.isNotEmpty()) {
            if (normTitle == normKw) return 1000
            if (normTitle.startsWith(normKw)) return 850 - (normTitle.length - normKw.length).coerceAtMost(100)
            if (normTitle.contains(normKw)) return 700 - (normTitle.length - normKw.length).coerceAtMost(150)
            if (normKw.length >= 2 && normKw.contains(normTitle) && normTitle.length >= 2) return 450
            val kwChars = normKw.toSet()
            val matchCount = kwChars.count { it in normTitle }
            val ratio = matchCount.toFloat() / kwChars.size.toFloat()
            if (normKw.length >= 2 && ratio >= 0.50f) {
                return (ratio * 320f).toInt()
            }
        }
        val normExtra = normalizeSearchText("${item.vodActor} ${item.vodDirector} ${item.vodRemarks}")
        if (normExtra.contains(normKw)) return 320
        val normContent = normalizeSearchText(item.vodContent)
        if (normContent.contains(normKw)) return 200
        return 0
    }

    private fun rankSearchResults(rawItems: List<VodItem>, normKw: String): List<VodItem> {
        val seenIds = HashSet<String>(rawItems.size)
        val deduped = ArrayList<VodItem>(rawItems.size)
        for (item in rawItems) {
            val uid = "${item.siteKey}_${item.vodId}_${item.vodName}"
            if (seenIds.add(uid)) deduped.add(item)
        }
        val bestPicByTitle = HashMap<String, String>()
        for (item in deduped) {
            val k = normalizeSearchText(item.vodName)
            val p = item.vodPic.trim()
            if (k.isNotEmpty() && p.isNotEmpty() && !bestPicByTitle.containsKey(k)) {
                bestPicByTitle[k] = p
            }
        }
        val items = deduped.map { item ->
            if (item.vodPic.trim().isEmpty()) {
                val shared = bestPicByTitle[normalizeSearchText(item.vodName)]
                if (!shared.isNullOrEmpty()) item.copy(vodPic = shared) else item
            } else item
        }
        if (normKw.isEmpty()) return items
        return items.mapNotNull { item ->
            val score = scoreSearchRelevance(item, normKw)
            if (score > 0) item to score else null
        }.sortedWith(
            compareByDescending<Pair<VodItem, Int>> { it.second }
                .thenByDescending { if (it.first.speedKbps > 0.0) it.first.speedKbps else -1.0 }
                .thenBy { if (it.first.latencyMs > 0) it.first.latencyMs else Int.MAX_VALUE }
        ).map { it.first }
    }

    private val siteReputationCache = java.util.concurrent.ConcurrentHashMap<String, Int>()

    fun getSiteReputation(siteKey: String): Int {
        if (siteKey.isBlank()) return 0
        siteReputationCache[siteKey]?.let { return it }
        val v = prefs.getInt("site_rep_$siteKey", 0)
        siteReputationCache[siteKey] = v
        return v
    }

    fun recordSitePlayOutcome(siteKey: String, success: Boolean) {
        if (siteKey.isBlank() || siteKey == "__local__" || siteKey == "__douban_hot__") return
        val cur = getSiteReputation(siteKey)
        val next = if (success) (cur + 1).coerceIn(-10, 10) else (cur - 2).coerceIn(-10, 10)
        siteReputationCache[siteKey] = next
        prefs.edit().putInt("site_rep_$siteKey", next).apply()
    }

    private fun siteLaunchPriority(site: TvBoxSite): Int {
        val rep = getSiteReputation(site.key)
        val builtinBonus = if (site.key.startsWith("builtin_")) 2 else 0
        val cloudBonus = if (isCloudDrivePrioritySite(site)) 1 else 0
        return rep * 10 + builtinBonus + cloudBonus
    }

    fun isCloudDriveHint(text: String): Boolean {
        val hint = text.lowercase(Locale.ROOT)
        if (hint.contains("玩偶姐姐")) return false
        return listOf(
            "玩偶", "四盘", "4盘", "网盘", "木偶", "蜡笔", "闪电", "二小", "虎斑", "雷鲸",
            "欧哥", "至臻", "多多", "天翼", "夸克", "阿里", "百度", "云盘", "小纸条", "米搜",
            "立播", "小米", "优汐", "盘搜", "易搜", "影搜", "七夜", "校长", "下饭", "大玩偶",
            "wogg", "fourpan", "pansou", "pansearch", "quark", "alipan", "yunpan", "yiso",
            "ouge", "zhizhen", "duoduo", "shandian", "erxiao", "huban", "leijing", "muou", "labi"
        ).any { hint.contains(it) }
    }

    private fun isCloudDrivePrioritySite(site: TvBoxSite): Boolean {
        return isCloudDriveHint("${site.name} ${site.api} ${site.key}")
    }

    private fun isUnsafeOrConfigSearchSite(site: TvBoxSite): Boolean {
        val api = site.api.trim()
        val apiLower = api.lowercase(Locale.ROOT)
        val nameLower = site.name.trim().lowercase(Locale.ROOT)
        // 1. 屏蔽带 Guard/Wex 反寄生加固壳的第三方 JAR 爬虫（在非原版壳内会触发强杀进程或 native 闪退，且同源已有无壳版）
        if (apiLower.endsWith("guard") || apiLower.contains("csp_wex") || apiLower == "csp_ygp") return true
        // 2. 屏蔽配置/登录/Token 工具类站点（非影视搜索站，且会加载额外工具 JAR）
        if (apiLower.contains("kungfu404") ||
            apiLower.contains("config") ||
            apiLower.contains("mydrive") ||
            apiLower.contains("push") ||
            apiLower.contains("local")
        ) return true
        if (nameLower.contains("设置token") ||
            nameLower.contains("配置") ||
            nameLower.contains("我的云盘") ||
            nameLower.contains("扫码") ||
            nameLower.contains("登入") ||
            nameLower.contains("登录")
        ) return true
        return false
    }

    suspend fun searchSitesConcurrently(
        sites: List<TvBoxSite>,
        keyword: String,
        threads: Int = getSearchThreads(),
        onPartialResults: (suspend (List<VodItem>) -> Unit)? = null
    ): List<VodItem> = withContext(Dispatchers.IO) {
        val allowJar = getEnableJarSpider()
        val blockAdult = getBlockAdultContent()
        val dedupedSites = sites
            .filter { !blockAdult || !isAdultSite(it) }
            .distinctBy { siteDedupeSignature(it) }
        val httpTargets = dedupedSites
            .filter { it.searchable && it.isHttpDirectSupported }
            .sortedByDescending { siteLaunchPriority(it) }
            .take(40)
        val allPluginCandidates = dedupedSites
            .filter { s ->
                s.searchable && !s.isHttpDirectSupported && !isUnsafeOrConfigSearchSite(s) && (
                    s.isXbpqOrXyq ||
                    (allowJar && s.isSpiderPlugin && !s.isPythonSpider && !s.isJsSpider)
                )
            }
        val (rawCloudPlugins, otherPlugins) = allPluginCandidates.partition { isCloudDrivePrioritySite(it) }
        val cloudPlugins = rawCloudPlugins.sortedByDescending { s ->
            val h = "${s.name} ${s.key} ${s.api}".lowercase(Locale.ROOT)
            val flagship = if (h.contains("玩偶") || h.contains("wogg") || h.contains("木偶") || h.contains("蜡笔") ||
                h.contains("闪电") || h.contains("二小") || h.contains("虎斑") || h.contains("雷鲸") ||
                h.contains("欧哥") || h.contains("至臻") || h.contains("多多")
            ) 80 else 0
            siteLaunchPriority(s) + 200 + flagship
        }
        val isLowMemoryBox = runCatching {
            val am = appContext.getSystemService(Context.ACTIVITY_SERVICE) as? android.app.ActivityManager
            val mi = android.app.ActivityManager.MemoryInfo()
            if (am != null) {
                am.getMemoryInfo(mi)
                mi.lowMemory || mi.availMem < 220L * 1024L * 1024L
            } else false
        }.getOrDefault(false)
        val filteredOtherPlugins = if (isLowMemoryBox) {
            emptyList()
        } else {
            otherPlugins
                .filterNot { it.isPythonSpider || it.isJsSpider }
                .sortedByDescending { siteLaunchPriority(it) }
                .take(8)
        }
        val pluginTargets = cloudPlugins + filteredOtherPlugins
        val cloudTargetKeys = cloudPlugins.map { it.key }.toSet()
        val targets = httpTargets + pluginTargets
        val httpThreads = threads.coerceIn(10, 14)
        val pluginThreads = 6
        appendSearchLog("searchStart: kw=\"$keyword\", http=${httpTargets.size}($httpThreads), plugin=${pluginTargets.size}(cloud=${cloudPlugins.size},$pluginThreads)")
        runCatching {
            val am = appContext.getSystemService(Context.ACTIVITY_SERVICE) as? android.app.ActivityManager
            val mi = android.app.ActivityManager.MemoryInfo()
            val availMb = if (am != null) { am.getMemoryInfo(mi); mi.availMem / (1024 * 1024) } else -1L
            java.io.File(appContext.filesDir, "last_search_trace.txt").writeText(
                "Start: ${java.util.Date()} kw=$keyword availMB=$availMb http=${httpTargets.size} cloud=${cloudPlugins.size} other=${filteredOtherPlugins.size}\n"
            )
        }
        if (targets.isEmpty()) return@withContext emptyList()
        val normKw = normalizeSearchText(keyword)
        val baseKw = extractBaseSearchKeyword(keyword)
        val normBaseKw = if (baseKw.isNotBlank()) normalizeSearchText(baseKw) else ""
        fun highRelevanceTier(item: VodItem): Int {
            if (normKw.isEmpty()) return 3
            val normTitle = normalizeSearchText(item.vodName)
            if (normTitle.isEmpty()) return 0
            if (normTitle == normKw) return 3
            if (normTitle.startsWith(normKw)) {
                val extraLen = normTitle.length - normKw.length
                return if (normKw.length == 1 && extraLen > 8) 0 else 2
            }
            if (normTitle.contains(normKw)) {
                val maxAllowedLen = when (normKw.length) {
                    1 -> 8
                    2 -> 14
                    else -> normKw.length + 14
                }
                return if (normTitle.length <= maxAllowedLen) 1 else 0
            }
            if (normBaseKw.length >= 2 && (normTitle == normBaseKw || normTitle.startsWith(normBaseKw) || normTitle.contains(normBaseKw))) {
                return if (normTitle.length <= normBaseKw.length + 16) 1 else 0
            }
            return 0
        }

        fun sortHighRel(list: List<VodItem>): List<VodItem> {
            return list.sortedWith(
                compareByDescending<VodItem> { highRelevanceTier(it) }
                    .thenByDescending { if (it.siteKey in cloudTargetKeys || isCloudDriveHint("${it.siteName} ${it.siteKey}")) 1 else 0 }
                    .thenBy { normalizeSearchText(it.vodName).length }
            )
        }

        // 三通道独立信号量：HTTP 直连、网盘插件、普通插件完全隔离，网盘源永不被普通插件排队拖慢
        val httpSem = Semaphore(httpThreads)
        val cloudSem = Semaphore(6)
        val otherPluginSem = Semaphore(2)
        // Triple(isHttp, isCloud, items)
        val channel = Channel<Triple<Boolean, Boolean, List<VodItem>>>(Channel.UNLIMITED)
        val errHandler = kotlinx.coroutines.CoroutineExceptionHandler { _, _ -> }
        val bgScope = kotlinx.coroutines.CoroutineScope(searchDispatcher + kotlinx.coroutines.SupervisorJob() + errHandler)
        val searchStartMs = System.currentTimeMillis()
        val httpJobs = httpTargets.map { site ->
            bgScope.launch {
                if (getSiteReputation(site.key) < 0) {
                    kotlinx.coroutines.delay(180L)
                }
                val part = runCatching {
                    httpSem.withPermit {
                        withTimeoutOrNull(3_200L) {
                            searchSite(site, keyword)
                        }.orEmpty()
                    }
                }.getOrDefault(emptyList())
                channel.trySend(Triple(true, false, part))
            }
        }
        val pluginJobs = pluginTargets.map { site ->
            bgScope.launch {
                val isCloud = site.key in cloudTargetKeys
                if (!isCloud) {
                    // 让网盘主 JAR 优先抢占加载锁，避免被慢速普通插件阻塞导致玩偶哥哥等网盘源超时
                    kotlinx.coroutines.delay(if (getSiteReputation(site.key) < 0) 500L else 300L)
                }
                val sem = if (isCloud) cloudSem else otherPluginSem
                val part = runCatching {
                    sem.withPermit {
                        val toMs = when {
                            isCloud && site.isSpiderPlugin -> 16_000L
                            isCloud -> 12_000L
                            site.isPythonSpider -> 8_000L
                            site.isSpiderPlugin -> 10_000L
                            else -> 6_000L
                        }
                        withTimeoutOrNull(toMs) {
                            searchSite(site, keyword, isCloudPriority = isCloud)
                        }.orEmpty()
                    }
                }.getOrDefault(emptyList())
                channel.trySend(Triple(false, isCloud, part))
            }
        }
        val jobs = httpJobs + pluginJobs

        val highRelList = mutableListOf<VodItem>()
        val lowRelList = mutableListOf<VodItem>()
        val seenKeys = mutableSetOf<String>()
        var lastEmitAt = 0L
        var receivedCount = 0
        var httpReceivedCount = 0
        var cloudReceivedCount = 0
        val cloudTargetsCount = cloudPlugins.size
        val httpEarlyStopThreshold = (httpTargets.size * 0.75).toInt()
        try {
            withTimeoutOrNull(24_000L) {
                while (receivedCount < targets.size) {
                    val (isHttp, isCloud, part) = channel.receive()
                    receivedCount++
                    if (isHttp) httpReceivedCount++
                    if (isCloud) cloudReceivedCount++
                    if (part.isNotEmpty()) {
                        var addedHigh = false
                        for (item in part) {
                            if (blockAdult && isAdultVodItem(item)) continue
                            val k = "${item.siteKey}_${item.vodId}"
                            if (!seenKeys.add(k)) continue
                            if (highRelevanceTier(item) > 0) {
                                highRelList.add(item)
                                addedHigh = true
                            } else {
                                lowRelList.add(item)
                            }
                        }
                        val now = System.currentTimeMillis()
                        if (addedHigh && onPartialResults != null && (lastEmitAt == 0L || now - lastEmitAt >= 350L)) {
                            lastEmitAt = now
                            onPartialResults.invoke(sortHighRel(highRelList))
                        }
                    }
                    val elapsed = System.currentTimeMillis() - searchStartMs
                    val cloudDone = cloudTargetsCount == 0 ||
                        cloudReceivedCount >= cloudTargetsCount ||
                        (cloudReceivedCount >= (cloudTargetsCount * 0.75).toInt().coerceAtLeast(1) && elapsed >= 10_500L) ||
                        elapsed >= 16_000L
                    if (highRelList.size >= 45 && httpReceivedCount >= httpEarlyStopThreshold && cloudDone && elapsed >= 5_000L) {
                        break
                    }
                }
            }
        } finally {
            jobs.forEach { it.cancel() }
            bgScope.cancel()
            channel.close()
        }

        fun isAcceptableLowRelevance(item: VodItem, highCount: Int): Boolean {
            if (normKw.length <= 1) return false
            val normTitle = normalizeSearchText(item.vodName)
            if (normTitle.isEmpty()) return false
            fun matchTarget(target: String): Boolean {
                if (target.length <= 1) return false
                var ki = 0
                for (ch in normTitle) {
                    if (ki < target.length && ch == target[ki]) ki++
                }
                var maxRun = 0
                for (i in target.indices) {
                    for (j in normTitle.indices) {
                        var run = 0
                        while (i + run < target.length && j + run < normTitle.length && target[i + run] == normTitle[j + run]) {
                            run++
                        }
                        if (run > maxRun) maxRun = run
                    }
                }
                return when {
                    highCount >= 8 -> {
                        val minOrdered = kotlin.math.ceil(target.length * 0.85).toInt().coerceAtLeast(2)
                        val minRun = minOf(target.length, 3)
                        ki >= minOrdered && maxRun >= minRun && normTitle.length <= target.length + 8
                    }
                    highCount > 0 -> {
                        val minOrdered = kotlin.math.ceil(target.length * 0.75).toInt().coerceAtLeast(2)
                        val minRun = minOf(target.length, 3)
                        ki >= minOrdered && maxRun >= minRun && normTitle.length <= target.length + 10
                    }
                    else -> {
                        val minOrdered = kotlin.math.ceil(target.length * 0.65).toInt().coerceAtLeast(2)
                        ki >= minOrdered && maxRun >= 2
                    }
                }
            }
            return matchTarget(normKw) || (normBaseKw.length >= 2 && matchTarget(normBaseKw))
        }
        val lowCap = when {
            highRelList.size >= 8 -> 10
            highRelList.isNotEmpty() -> 16
            else -> 40
        }
        val filteredLowRel = lowRelList
            .filter { isAcceptableLowRelevance(it, highRelList.size) }
            .take(lowCap)
        val finalOrdered = sortHighRel(highRelList) + filteredLowRel
        appendSearchLog("searchDone: received=$receivedCount/${targets.size}, high=${highRelList.size}, lowKept=${filteredLowRel.size}/${lowRelList.size}")
        onPartialResults?.invoke(finalOrdered)
        finalOrdered
    }

    suspend fun searchSite(
        site: TvBoxSite,
        keyword: String,
        page: Int = 1,
        isCloudPriority: Boolean = false
    ): List<VodItem> {
        val blockAdult = getBlockAdultContent()
        if (blockAdult && isAdultSite(site)) return emptyList()
        if (!site.isAnySupported || !site.searchable) return emptyList()
        val startMs = System.currentTimeMillis()
        if (!site.isHttpDirectSupported) {
            if (!site.isXbpqOrXyq && !site.isPythonSpider && !site.isJsSpider && !getEnableJarSpider()) return emptyList()
            val jarUrl = if (getEnableJarSpider()) site.jar.ifBlank { siteSpiderJarMap[site.key].orEmpty() } else ""
            runCatching {
                val kind = when {
                    site.isPythonSpider -> "PY"
                    site.isJsSpider -> "JS"
                    site.isXbpqOrXyq -> "XBPQ"
                    else -> "JAR"
                }
                java.io.File(appContext.filesDir, "last_search_trace.txt").appendText(
                    "  -> [$kind] ${site.name} (${site.api}) jar=${jarUrl.takeLast(36)}\n"
                )
            }
            val primaryKw = keyword.trim()
            val fallbackKws = buildSearchFallbackKeywords(primaryKw)
            val res = runCatching {
                var found = spiderManager.searchContent(
                    site = site,
                    configSpiderUrl = jarUrl,
                    keyword = primaryKw,
                    isCloudPriority = isCloudPriority || isCloudDrivePrioritySite(site)
                )
                if (found.isEmpty()) {
                    for (fbKw in fallbackKws) {
                        found = spiderManager.searchContent(
                            site = site,
                            configSpiderUrl = jarUrl,
                            keyword = fbKw,
                            isCloudPriority = isCloudPriority || isCloudDrivePrioritySite(site)
                        )
                        if (found.isNotEmpty()) break
                    }
                }
                found
            }
            val ms = (System.currentTimeMillis() - startMs).toInt().coerceAtLeast(1)
            val rawItems = res.getOrDefault(emptyList())
            val items = if (blockAdult) rawItems.filterNot { isAdultVodItem(it) } else rawItems
            runCatching {
                val errMsg = res.exceptionOrNull()?.let { " err=${it.javaClass.simpleName}:${it.message}" }.orEmpty()
                java.io.File(appContext.filesDir, "last_search_trace.txt").appendText(
                    "  <- [DONE] ${site.name} items=${items.size} (${ms}ms)$errMsg\n"
                )
            }
            if (items.isNotEmpty()) {
                appendSearchLog("[OK-JAR] ${site.name} -> ${items.size}条 (${ms}ms)")
            }
            return items.map { it.copy(latencyMs = ms) }
        }
        val wd = URLEncoder.encode(keyword.trim(), "UTF-8")
        if (site.isAppYsV2) {
            val base = if (site.effectiveApi.endsWith("/")) site.effectiveApi else "${site.effectiveApi}/"
            val res = runCatching {
                httpGetText("${base}search?text=$wd&pg=$page", 2_000, 2_600, allowSchemeFallback = false)
            }
            val ms = (System.currentTimeMillis() - startMs).toInt().coerceAtLeast(1)
            if (res.isFailure) {
                appendSearchLog("[ERR] ${site.name} (AppYsV2): ${res.exceptionOrNull()?.javaClass?.simpleName}: ${res.exceptionOrNull()?.message}")
                return emptyList()
            }
            val rawParsed = parseVodList(res.getOrNull().orEmpty(), site)
            var parsed = (if (blockAdult) rawParsed.filterNot { isAdultVodItem(it) } else rawParsed)
            if (parsed.isEmpty()) {
                for (fbKw in buildSearchFallbackKeywords(keyword.trim())) {
                    val fbWd = URLEncoder.encode(fbKw, "UTF-8")
                    val fbRaw = runCatching {
                        httpGetText("${base}search?text=$fbWd&pg=$page", 1_800, 2_200, allowSchemeFallback = false)
                    }.getOrNull().orEmpty()
                    val fbList = parseVodList(fbRaw, site).let { l -> if (blockAdult) l.filterNot { isAdultVodItem(it) } else l }
                    if (fbList.isNotEmpty()) {
                        parsed = fbList
                        break
                    }
                }
            }
            val finalMs = (System.currentTimeMillis() - startMs).toInt().coerceAtLeast(1)
            appendSearchLog("[${if (parsed.isEmpty()) "0" else "OK"}] ${site.name} (AppYsV2) -> ${parsed.size}条 (${finalMs}ms)")
            return parsed.map { it.copy(latencyMs = finalMs) }
        }
        // 先请求轻量的 ac=list（体积小、速度快且兼容性最高），存活但无结果时再回退 ac=videolist
        val firstUrl = appendQuery(site.effectiveApi, "ac=list&wd=$wd&pg=$page")
        val firstRes = runCatching {
            httpGetText(firstUrl, 2_000, 2_600, allowSchemeFallback = false)
        }
        if (firstRes.isFailure) {
            val err = firstRes.exceptionOrNull()
            appendSearchLog("[ERR] ${site.name}: ${err?.javaClass?.simpleName}: ${err?.message} (${site.effectiveApi})")
            return emptyList()
        }
        val raw = firstRes.getOrNull().orEmpty()
        val rawItems = parseVodList(raw, site)
        val items = if (blockAdult) rawItems.filterNot { isAdultVodItem(it) } else rawItems
        if (items.isNotEmpty()) {
            val ms = (System.currentTimeMillis() - startMs).toInt().coerceAtLeast(1)
            appendSearchLog("[OK] ${site.name} -> ${items.size}条 (${ms}ms)")
            return items.map { it.copy(latencyMs = ms) }
        }
        val trimmedRaw = raw.trim()
        val isStructuredEmpty = trimmedRaw.startsWith("{") || trimmedRaw.startsWith("<")
        val vlItems = if (isStructuredEmpty) {
            emptyList()
        } else {
            val vlRes = runCatching {
                httpGetText(appendQuery(site.effectiveApi, "ac=videolist&wd=$wd&pg=$page"), 1_800, 2_400, allowSchemeFallback = false)
            }
            val vlRaw = vlRes.getOrNull().orEmpty()
            val rawVlItems = parseVodList(vlRaw, site)
            if (blockAdult) rawVlItems.filterNot { isAdultVodItem(it) } else rawVlItems
        }
        if (vlItems.isNotEmpty()) {
            val ms = (System.currentTimeMillis() - startMs).toInt().coerceAtLeast(1)
            appendSearchLog("[OK-VL] ${site.name} -> ${vlItems.size}条 (${ms}ms)")
            return vlItems.map { it.copy(latencyMs = ms) }
        }
        // 原词返回 0 条（即使接口返回了合法空 JSON/XML）也自动用去集/去季/去空格后的主剧名重试
        for (fbKw in buildSearchFallbackKeywords(keyword.trim())) {
            val fbWd = URLEncoder.encode(fbKw, "UTF-8")
            val fbUrl = appendQuery(site.effectiveApi, "ac=list&wd=$fbWd&pg=$page")
            val fbRaw = runCatching { httpGetText(fbUrl, 1_800, 2_200, allowSchemeFallback = false) }.getOrNull().orEmpty()
            val fbParsed = parseVodList(fbRaw, site).let { l -> if (blockAdult) l.filterNot { isAdultVodItem(it) } else l }
            if (fbParsed.isNotEmpty()) {
                val fbMs = (System.currentTimeMillis() - startMs).toInt().coerceAtLeast(1)
                appendSearchLog("[OK-FB] ${site.name} ($fbKw) -> ${fbParsed.size}条 (${fbMs}ms)")
                return fbParsed.map { it.copy(latencyMs = fbMs) }
            }
        }
        val ms = (System.currentTimeMillis() - startMs).toInt().coerceAtLeast(1)
        val preview = raw.replace("\n", " ").take(80)
        appendSearchLog("[EMPTY] ${site.name} (${ms}ms) listLen=${raw.length} preview=$preview")
        return emptyList()
    }


    private fun extractResolutionHint(text: String): String {
        val u = text.uppercase(Locale.ROOT)
        return when {
            u.contains("4K") || u.contains("2160P") -> "4K"
            u.contains("1080P") || u.contains("1080I") -> "1080P"
            u.contains("720P") -> "720P"
            u.contains("480P") -> "480P"
            else -> ""
        }
    }

    private fun resolutionFromDimensions(w: Int, h: Int): String {
        return when {
            h >= 2000 || w >= 3800 -> "4K"
            h >= 1000 || w >= 1900 -> "1080P"
            h >= 700 || w >= 1200 -> "720P"
            h >= 460 -> "480P"
            else -> ""
        }
    }

    private fun resolveRelativeUrl(baseUrl: String, rel: String): String {
        val clean = rel.trim()
        if (clean.startsWith("http://") || clean.startsWith("https://")) return clean
        return runCatching { URI(baseUrl).resolve(clean).toString() }.getOrDefault(clean)
    }

    private suspend fun probeStreamSpeedAndResolution(streamUrl: String): Pair<Double, String> {
        var targetUrl = streamUrl.trim()
        if (!targetUrl.startsWith("http://") && !targetUrl.startsWith("https://")) return -1.0 to ""
        var resLabel = extractResolutionHint(targetUrl)

        if (targetUrl.lowercase(Locale.ROOT).contains(".m3u8")) {
            val m3u8Text = runCatching { httpGetText(targetUrl, 2_000, 2_500) }.getOrNull().orEmpty()
            if (m3u8Text.isNotEmpty()) {
                val resMatch = Regex("RESOLUTION=(\\d+)x(\\d+)").findAll(m3u8Text).mapNotNull { m ->
                    val w = m.groupValues[1].toIntOrNull() ?: 0
                    val h = m.groupValues[2].toIntOrNull() ?: 0
                    w to h
                }.maxByOrNull { it.second }
                if (resMatch != null) {
                    val detected = resolutionFromDimensions(resMatch.first, resMatch.second)
                    if (detected.isNotEmpty()) resLabel = detected
                }
                var firstSub = m3u8Text.lineSequence()
                    .map { it.trim() }
                    .firstOrNull { it.isNotEmpty() && !it.startsWith("#") }
                if (!firstSub.isNullOrEmpty()) {
                    var resolved = resolveRelativeUrl(targetUrl, firstSub)
                    if (resolved.lowercase(Locale.ROOT).contains(".m3u8")) {
                        val subText = runCatching { httpGetText(resolved, 2_000, 2_500) }.getOrNull().orEmpty()
                        val seg = subText.lineSequence().map { it.trim() }.firstOrNull { it.isNotEmpty() && !it.startsWith("#") }
                        if (!seg.isNullOrEmpty()) resolved = resolveRelativeUrl(resolved, seg)
                    }
                    targetUrl = resolved
                }
            }
        }

        val speedKbps = runCatching {
            val conn = (URL(targetUrl).openConnection() as HttpURLConnection).apply {
                if (this is javax.net.ssl.HttpsURLConnection) {
                    tvBoxSslSocketFactory?.let { sslSocketFactory = it }
                    hostnameVerifier = tvBoxHostnameVerifier
                }
                connectTimeout = 2_200
                readTimeout = 2_500
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", "Mozilla/5.0")
                setRequestProperty("Range", "bytes=0-262143")
            }
            val t0 = System.nanoTime()
            var totalBytes = 0
            conn.inputStream.use { input ->
                val buf = ByteArray(16384)
                while (totalBytes < 262144) {
                    val n = input.read(buf)
                    if (n <= 0) break
                    totalBytes += n
                }
            }
            conn.disconnect()
            val elapsedSec = ((System.nanoTime() - t0) / 1_000_000_000.0).coerceAtLeast(0.05)
            if (totalBytes >= 1024) (totalBytes / 1024.0) / elapsedSec else -1.0
        }.getOrDefault(-1.0)

        return speedKbps to resLabel
    }

    suspend fun probeSearchResultsMetrics(
        items: List<VodItem>,
        sites: List<TvBoxSite>,
        keyword: String,
        onUpdated: suspend (List<VodItem>) -> Unit
    ): List<VodItem> = withContext(Dispatchers.IO) {
        if (items.isEmpty()) return@withContext items
        val siteMap = sites.associateBy { it.key }
        val siteApiMap = sites.associateBy { it.effectiveApi }
        val normKw = normalizeSearchText(keyword)
        val initial = items.map { item ->
            if (item.resolutionLabel.isEmpty()) {
                val hint = extractResolutionHint("${item.vodName} ${item.vodRemarks}")
                if (hint.isNotEmpty()) item.copy(resolutionLabel = hint) else item
            } else item
        }
        onUpdated(initial)

        // 仅对直连 HTTP 站点执行后台测速，避免在搜索结果页触发第三方 spider.jar 下载 MyCrypto/Go 代理或引发闪退
        val nonDouban = initial.filter { item ->
            if (item.siteKey == "__douban_hot__" || item.vodId.startsWith("douban_")) return@filter false
            val st = (if (item.siteApi.isNotEmpty()) siteApiMap[item.siteApi] else null) ?: siteMap[item.siteKey]
            st?.isHttpDirectSupported == true
        }
        val bySite = nonDouban.distinctBy { it.siteKey }
        val extra = nonDouban.filter { item -> bySite.none { it.siteKey == item.siteKey && it.vodId == item.vodId } }
        val candidates = (bySite + extra).distinctBy { "${it.siteKey}_${it.vodId}" }.take(10)
        if (candidates.isEmpty()) return@withContext initial

        val siteSpeedMap = java.util.concurrent.ConcurrentHashMap<String, Double>()
        val itemResMap = java.util.concurrent.ConcurrentHashMap<String, String>()
        val itemEpCountMap = java.util.concurrent.ConcurrentHashMap<String, Int>()
        val sem = Semaphore(4)
        val lastEmitMs = java.util.concurrent.atomic.AtomicLong(0L)
        val emitMutex = kotlinx.coroutines.sync.Mutex()

        fun buildRankedSnapshot(): List<VodItem> {
            val enriched = initial.map { item ->
                val kbps = siteSpeedMap[item.siteKey] ?: item.speedKbps
                val res = itemResMap["${item.siteKey}_${item.vodId}"] ?: item.resolutionLabel
                val epCount = itemEpCountMap["${item.siteKey}_${item.vodId}"] ?: item.episodeCount
                if (kbps != item.speedKbps || res != item.resolutionLabel || epCount != item.episodeCount) {
                    item.copy(speedKbps = kbps, resolutionLabel = res, episodeCount = epCount)
                } else item
            }
            return enriched
        }

        suspend fun maybeEmitIncremental() {
            val now = System.currentTimeMillis()
            val prev = lastEmitMs.get()
            if (now - prev < 1200L) return
            if (!lastEmitMs.compareAndSet(prev, now)) return
            emitMutex.lock()
            try {
                onUpdated(buildRankedSnapshot())
            } finally {
                emitMutex.unlock()
            }
        }

        withTimeoutOrNull(9_500L) {
            coroutineScope {
                candidates.map { item ->
                    async {
                        sem.withPermit {
                            val site = (if (item.siteApi.isNotEmpty()) siteApiMap[item.siteApi] else null) ?: siteMap[item.siteKey] ?: return@withPermit
                            val detail = runCatching { fetchVodDetail(site, item.vodId) }.getOrNull() ?: return@withPermit
                            val epCount = detail.playLines.maxOfOrNull { it.episodes.size } ?: 0
                            if (epCount > 0) {
                                itemEpCountMap["${item.siteKey}_${item.vodId}"] = epCount
                            }
                            val allUrls = detail.playLines.flatMap { it.episodes }.map { it.url.trim() }
                            val streamUrl = allUrls.firstOrNull {
                                val l = it.lowercase(Locale.ROOT)
                                l.contains(".m3u8") || l.contains(".mp4") || l.contains(".flv") || l.contains(".ts")
                            } ?: allUrls.firstOrNull {
                                val l = it.lowercase(Locale.ROOT)
                                (l.startsWith("http://") || l.startsWith("https://")) && !l.contains(".html") && !l.contains(".htm")
                            } ?: run {
                                maybeEmitIncremental()
                                return@withPermit
                            }
                            val (kbps, res) = runCatching { probeStreamSpeedAndResolution(streamUrl) }.getOrDefault(-1.0 to "")
                            if (kbps > 0.0) {
                                siteSpeedMap[item.siteKey] = kbps
                                recordSitePlayOutcome(item.siteKey, true)
                            } else {
                                recordSitePlayOutcome(item.siteKey, false)
                            }
                            if (res.isNotEmpty()) {
                                itemResMap["${item.siteKey}_${item.vodId}"] = res
                            }
                            maybeEmitIncremental()
                        }
                    }
                }.awaitAll()
            }
        }

        val ranked = buildRankedSnapshot()
        onUpdated(ranked)
        ranked
    }

    suspend fun resolveSpiderPlayInfo(site: TvBoxSite, flag: String, id: String): TvBoxSpiderManager.SpiderPlayResult? {
        if (site.isHttpDirectSupported || (!site.isPythonSpider && !site.isJsSpider && !site.isXbpqOrXyq && !getEnableJarSpider())) return null
        val jarUrl = site.jar.ifBlank { siteSpiderJarMap[site.key].orEmpty() }
        return spiderManager.playerContentResult(site, jarUrl, flag, id)
    }

    suspend fun resolveSpiderPlayResult(site: TvBoxSite, flag: String, id: String): Pair<String, Map<String, String>>? {
        return resolveSpiderPlayInfo(site, flag, id)?.let { it.url to it.headers }
    }

    suspend fun resolveSpiderPlayUrl(site: TvBoxSite, flag: String, id: String): String? {
        return resolveSpiderPlayResult(site, flag, id)?.first
    }

    suspend fun fetchVodDetail(site: TvBoxSite, vodId: String): VodDetail {
        if (!site.isHttpDirectSupported) {
            if (site.isAnySupported && (site.isXbpqOrXyq || site.isPythonSpider || site.isJsSpider || getEnableJarSpider())) {
                val jarUrl = if (getEnableJarSpider()) site.jar.ifBlank { siteSpiderJarMap[site.key].orEmpty() } else ""
                val spDetail = spiderManager.detailContent(site, jarUrl, vodId)
                if (spDetail != null) return spDetail
            }
            throw IllegalStateException("该插件站点暂未返回详情")
        }
        if (site.isAppYsV2) {
            val base = if (site.effectiveApi.endsWith("/")) site.effectiveApi else "${site.effectiveApi}/"
            val raw = httpGetText("${base}video_detail?id=${URLEncoder.encode(vodId, "UTF-8")}")
            val dataObj = JSONObject(raw).optJSONObject("data")
            if (dataObj != null) {
                val item = jsonToVodItem(dataObj, site)
                val lines = mutableListOf<VodPlayLine>()
                val urlArr = dataObj.optJSONArray("vod_url_with_player")
                if (urlArr != null) {
                    for (i in 0 until urlArr.length()) {
                        val uo = urlArr.optJSONObject(i) ?: continue
                        val flag = uo.optString("name").ifBlank { uo.optString("code") }.ifBlank { "线路 ${i + 1}" }
                        val eps = parseEpisodeList(uo.optString("url"))
                        if (eps.isNotEmpty()) lines.add(VodPlayLine(flag, eps))
                    }
                }
                if (lines.isEmpty()) {
                    lines.addAll(parsePlayLines(dataObj.optString("vod_play_from"), dataObj.optString("vod_play_url")))
                }
                return VodDetail(item = item, playLines = lines)
            }
        }
        val raw = httpGetText(appendQuery(site.effectiveApi, "ac=detail&ids=${URLEncoder.encode(vodId, "UTF-8")}"))
        val trimmed = raw.trim()
        if (trimmed.startsWith("{")) {
            val obj = JSONObject(trimmed)
            val arr = obj.optJSONArray("list")
            if (arr != null && arr.length() > 0) {
                val vo = arr.getJSONObject(0)
                val item = jsonToVodItem(vo, site)
                val playFrom = vo.optString("vod_play_from")
                val playUrl = vo.optString("vod_play_url")
                return VodDetail(item = item, playLines = parsePlayLines(playFrom, playUrl))
            }
        } else if (trimmed.startsWith("<")) {
            val details = parseXmlVodList(trimmed, site, includePlayLines = true)
            if (details.isNotEmpty()) return details.first()
        }
        throw IllegalStateException("未获取到影片详情")
    }

    /**
     * 豆瓣热门影视推荐（当默认站为 csp_ 插件源时用于展示热门片单，点击可直接跨站聚合搜索播放）
     */
    private val doubanHotCache = java.util.concurrent.ConcurrentHashMap<String, List<VodItem>>()

    private fun parseDoubanItemsArray(arr: org.json.JSONArray): List<VodItem> = buildList {
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val title = o.optString("title").trim()
            if (title.isEmpty()) continue
            val rate = o.optString("rate").trim()
            val isNew = o.optBoolean("is_new", false)
            val remark = when {
                rate.isNotBlank() && isNew -> "新上 · $rate"
                rate.isNotBlank() -> "豆瓣 $rate"
                isNew -> "近期新上线"
                else -> "近期热播"
            }
            add(
                VodItem(
                    vodId = "douban_${o.optString("id")}",
                    vodName = title,
                    vodPic = o.optString("cover"),
                    vodRemarks = remark,
                    siteKey = "__douban_hot__",
                    siteName = "近期热播"
                )
            )
        }
    }

    private fun fetchDoubanSubjectList(doubanType: String, doubanTag: String, limit: Int = 30): List<VodItem> {
        val encodedTag = URLEncoder.encode(doubanTag, "UTF-8")
        for (sortMode in listOf("time", "recommend")) {
            val url = "https://movie.douban.com/j/search_subjects?type=$doubanType&tag=$encodedTag&sort=$sortMode&page_limit=$limit&page_start=0"
            val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 10_000
                readTimeout = 12_000
                setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/126.0 Mobile Safari/537.36")
                setRequestProperty("Referer", "https://movie.douban.com/")
            }
            val list = try {
                if (conn.responseCode in 200..299) {
                    val text = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                    val arr = JSONObject(text).optJSONArray("subjects")
                    if (arr != null) parseDoubanItemsArray(arr) else emptyList()
                } else emptyList()
            } catch (_: Exception) {
                emptyList()
            } finally {
                conn.disconnect()
            }
            if (list.isNotEmpty()) return list
        }
        return emptyList()
    }

    private fun fetchDoubanNewSearchSubjects(tags: String, sort: String = "U"): List<VodItem> {
        val encodedTags = URLEncoder.encode(tags, "UTF-8")
        for (sortParam in listOf(sort, "T", "U")) {
            val url = "https://movie.douban.com/j/new_search_subjects?sort=$sortParam&range=0,10&tags=$encodedTags&start=0"
            val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 10_000
                readTimeout = 12_000
                setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/126.0 Mobile Safari/537.36")
                setRequestProperty("Referer", "https://movie.douban.com/")
            }
            val list = try {
                if (conn.responseCode in 200..299) {
                    val text = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                    val arr = JSONObject(text).optJSONArray("data")
                    if (arr != null) parseDoubanItemsArray(arr) else emptyList()
                } else emptyList()
            } catch (_: Exception) {
                emptyList()
            } finally {
                conn.disconnect()
            }
            if (list.isNotEmpty()) return list
        }
        return emptyList()
    }

    fun getCachedDoubanHot(category: String): List<VodItem> {
        doubanHotCache[category]?.takeIf { it.isNotEmpty() }?.let { return it }
        val raw = prefs.getString("douban_disk_cache_$category", null) ?: return emptyList()
        val list = runCatching {
            val obj = JSONObject(raw)
            val savedAt = obj.optLong("ts", 0L)
            if (System.currentTimeMillis() - savedAt > 6 * 3600_000L) return emptyList()
            val arr = obj.optJSONArray("items") ?: return emptyList()
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    add(
                        VodItem(
                            vodId = o.optString("id"),
                            vodName = o.optString("name"),
                            vodPic = o.optString("pic"),
                            vodRemarks = o.optString("rem"),
                            siteKey = "__douban_hot__",
                            siteName = "近期热播"
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
        if (list.isNotEmpty()) doubanHotCache[category] = list
        return list
    }

    private fun saveDoubanDiskCache(category: String, list: List<VodItem>) {
        if (list.isEmpty()) return
        runCatching {
            val arr = JSONArray()
            list.take(42).forEach { it ->
                arr.put(
                    JSONObject()
                        .put("id", it.vodId)
                        .put("name", it.vodName)
                        .put("pic", it.vodPic)
                        .put("rem", it.vodRemarks)
                )
            }
            val obj = JSONObject().put("ts", System.currentTimeMillis()).put("items", arr)
            prefs.edit().putString("douban_disk_cache_$category", obj.toString()).apply()
        }
    }

    suspend fun fetchDoubanHot(category: String = "all"): List<VodItem> = withContext(Dispatchers.IO) {
        doubanHotCache[category]?.takeIf { it.isNotEmpty() }?.let { return@withContext it }
        if (category.equals("all", ignoreCase = true)) {
            val subCats = listOf("tv", "movie", "show", "us", "us_show", "jp", "jp_show", "kr", "kr_show", "th", "th_show")
            val lists = coroutineScope {
                subCats.map { c -> async { runCatching { fetchDoubanHot(c) }.getOrDefault(emptyList()) } }.awaitAll()
            }
            val merged = mutableListOf<VodItem>()
            val seenIds = mutableSetOf<String>()
            val maxRounds = (lists.maxOfOrNull { it.size } ?: 0).coerceAtMost(8)
            for (r in 0 until maxRounds) {
                for (lst in lists) {
                    val item = lst.getOrNull(r) ?: continue
                    if (seenIds.add(item.vodId)) {
                        merged.add(item)
                        if (merged.size >= 42) break
                    }
                }
                if (merged.size >= 42) break
            }
            if (merged.isNotEmpty()) {
                doubanHotCache[category] = merged
                saveDoubanDiskCache(category, merged)
            }
            return@withContext merged
        }
        suspend fun fetchChinaHotAndNew(tags: String): List<VodItem> = coroutineScope {
            val hotDef = async { fetchDoubanNewSearchSubjects(tags, "U") }
            val newDef = async { fetchDoubanNewSearchSubjects(tags, "T") }
            val hotList = hotDef.await()
            val newList = newDef.await()
            val out = mutableListOf<VodItem>()
            val seen = mutableSetOf<String>()
            val maxLen = maxOf(hotList.size, newList.size)
            for (i in 0 until maxLen) {
                hotList.getOrNull(i)?.let { if (seen.add(it.vodId)) out.add(it) }
                newList.getOrNull(i)?.let { if (seen.add(it.vodId)) out.add(it) }
                if (out.size >= 35) break
            }
            out
        }
        val list = when (category.lowercase()) {
            "movie" -> fetchChinaHotAndNew("电影,中国大陆")
                .ifEmpty { fetchDoubanSubjectList("movie", "华语", 30) }
            "show" -> fetchChinaHotAndNew("综艺,中国大陆")
                .ifEmpty { fetchChinaHotAndNew("真人秀,中国大陆") }
                .ifEmpty { fetchDoubanSubjectList("tv", "综艺", 30) }
            "us" -> fetchDoubanSubjectList("tv", "美剧", 30)
            "us_show" -> fetchDoubanNewSearchSubjects("综艺,美国", "U")
                .ifEmpty { fetchDoubanNewSearchSubjects("真人秀,美国", "U") }
            "jp" -> fetchDoubanSubjectList("tv", "日剧", 30)
            "jp_show" -> fetchDoubanNewSearchSubjects("综艺,日本", "U")
                .ifEmpty { fetchDoubanNewSearchSubjects("真人秀,日本", "U") }
            "kr" -> fetchDoubanSubjectList("tv", "韩剧", 30)
            "kr_show" -> fetchDoubanNewSearchSubjects("综艺,韩国", "U")
                .ifEmpty { fetchDoubanNewSearchSubjects("真人秀,韩国", "U") }
            "th" -> fetchDoubanNewSearchSubjects("电视剧,泰国", "U")
                .ifEmpty { fetchDoubanNewSearchSubjects("泰剧", "U") }
                .ifEmpty { fetchDoubanSubjectList("tv", "泰剧", 30) }
            "th_show" -> fetchDoubanNewSearchSubjects("综艺,泰国", "U")
                .ifEmpty { fetchDoubanNewSearchSubjects("真人秀,泰国", "U") }
            else -> fetchChinaHotAndNew("电视剧,中国大陆")
                .ifEmpty { fetchDoubanSubjectList("tv", "国产剧", 30) }
        }
        if (list.isNotEmpty()) {
            doubanHotCache[category] = list
            saveDoubanDiskCache(category, list)
        }
        list
    }

    private val onlineSuggestCache = android.util.LruCache<String, List<String>>(240)
    private val suggestHttpClient: okhttp3.OkHttpClient by lazy {
        okhttp3.OkHttpClient.Builder()
            .connectTimeout(1200, java.util.concurrent.TimeUnit.MILLISECONDS)
            .readTimeout(1500, java.util.concurrent.TimeUnit.MILLISECONDS)
            .callTimeout(1800, java.util.concurrent.TimeUnit.MILLISECONDS)
            .connectionPool(okhttp3.ConnectionPool(8, 120, java.util.concurrent.TimeUnit.SECONDS))
            .followRedirects(true)
            .build()
    }

    fun getAllCachedDoubanTitles(): List<String> {
        return doubanHotCache.values.flatten().map { it.vodName }.filter { it.isNotBlank() }.distinct()
    }

    suspend fun fetchOnlineTitleSuggestions(query: String): List<String> = withContext(Dispatchers.IO) {
        val q = query.trim()
        if (q.isEmpty()) return@withContext emptyList()
        val cacheKey = q.lowercase(Locale.ROOT)
        onlineSuggestCache.get(cacheKey)?.let { return@withContext it }

        val enc = URLEncoder.encode(q, "UTF-8")
        val htmlTagRegex = Regex("<[^>]+>")
        fun getTextFast(url: String, referer: String? = null): String? = runCatching {
            val rb = okhttp3.Request.Builder()
                .url(url)
                .header("User-Agent", "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36")
                .header("Accept", "application/json, text/plain, */*")
            if (!referer.isNullOrBlank()) rb.header("Referer", referer)
            suggestHttpClient.newCall(rb.build()).execute().use { resp ->
                if (resp.isSuccessful) resp.body?.string() else null
            }
        }.getOrNull()

        // 竞速返回：5 个联想接口并发复用 Keep-Alive 长连接，首个非空结果返回后最多再等 120ms 合并其余快源，立即丢弃慢源实现秒出
        val results = coroutineScope {
            val ch = Channel<Pair<Int, List<String>>>(Channel.UNLIMITED)
            val jobs = listOf(
                // 0. 爱奇艺移动端联想接口（主力，原生支持拼音首字母、全拼与中文）
                launch {
                    val list = runCatching {
                        val raw = getTextFast("https://suggest.video.iqiyi.com/?if=mobile&key=$enc", "https://m.iqiyi.com/")
                            ?: return@runCatching emptyList()
                        val arr = JSONObject(raw).optJSONArray("data") ?: return@runCatching emptyList()
                        buildList {
                            for (i in 0 until arr.length()) {
                                val name = arr.optJSONObject(i)?.optString("name")?.trim().orEmpty()
                                if (name.isNotBlank()) add(name)
                            }
                        }
                    }.getOrDefault(emptyList())
                    ch.trySend(0 to list)
                },
                // 1. 腾讯视频 Smartbox 联想接口
                launch {
                    val list = runCatching {
                        val raw = getTextFast("https://s.video.qq.com/smartbox?plat=2&ver=0&num=20&otype=json&query=$enc", "https://v.qq.com/")
                            ?: return@runCatching emptyList()
                        val jsonStr = raw.trim().removePrefix("QZOutputJson=").trimEnd(';', ' ')
                        val root = JSONObject(jsonStr)
                        val arr = root.optJSONArray("item") ?: root.optJSONArray("smartbox") ?: return@runCatching emptyList()
                        buildList {
                            for (i in 0 until arr.length()) {
                                val o = arr.optJSONObject(i) ?: continue
                                val w = o.optString("word").ifBlank { o.optString("title") }.trim()
                                if (w.isNotBlank()) add(w)
                            }
                        }
                    }.getOrDefault(emptyList())
                    ch.trySend(1 to list)
                },
                // 2. 豆瓣影视联想接口
                launch {
                    val list = runCatching {
                        val raw = getTextFast("https://movie.douban.com/j/subject_suggest?q=$enc", "https://movie.douban.com/")
                            ?: return@runCatching emptyList()
                        val arr = JSONArray(raw)
                        buildList {
                            for (i in 0 until arr.length()) {
                                val t = arr.optJSONObject(i)?.optString("title")?.trim().orEmpty()
                                if (t.isNotBlank()) add(t)
                            }
                        }
                    }.getOrDefault(emptyList())
                    ch.trySend(2 to list)
                },
                // 3. 优酷 / 搜库影视联想接口
                launch {
                    val list = runCatching {
                        val raw = getTextFast("https://tip.soku.com/search_tip_1?query=$enc", "https://www.youku.com/")
                            ?: return@runCatching emptyList()
                        val arr = JSONObject(raw).optJSONArray("r") ?: return@runCatching emptyList()
                        buildList {
                            for (i in 0 until arr.length()) {
                                val w = arr.optJSONObject(i)?.optString("w")?.trim().orEmpty()
                                if (w.isNotBlank()) add(w)
                            }
                        }
                    }.getOrDefault(emptyList())
                    ch.trySend(3 to list)
                },
                // 4. 芒果 TV 联想接口
                launch {
                    val list = runCatching {
                        val raw = getTextFast("https://mobileso.bz.mgtv.com/msite/autocomplete?q=$enc", "https://www.mgtv.com/")
                            ?: return@runCatching emptyList()
                        val data = JSONObject(raw).optJSONObject("data")
                        val arr = data?.optJSONArray("items") ?: JSONObject(raw).optJSONArray("data") ?: return@runCatching emptyList()
                        buildList {
                            for (i in 0 until arr.length()) {
                                val o = arr.optJSONObject(i) ?: continue
                                val w = o.optString("name").ifBlank { o.optString("word") }.trim()
                                if (w.isNotBlank()) add(w)
                            }
                        }
                    }.getOrDefault(emptyList())
                    ch.trySend(4 to list)
                }
            )

            val buckets = arrayOfNulls<List<String>>(jobs.size)
            var receivedCount = 0
            var gotNonEmpty = false
            val hardDeadline = System.currentTimeMillis() + 1_500L
            var softDeadline = hardDeadline

            while (receivedCount < jobs.size) {
                val remain = (softDeadline - System.currentTimeMillis()).coerceAtLeast(0L)
                if (remain <= 0L) break
                val item = withTimeoutOrNull(remain) { ch.receive() } ?: break
                buckets[item.first] = item.second
                receivedCount++
                if (!gotNonEmpty && item.second.isNotEmpty()) {
                    gotNonEmpty = true
                    softDeadline = minOf(hardDeadline, System.currentTimeMillis() + 120L)
                }
            }
            jobs.forEach { it.cancel() }
            ch.close()

            buildList {
                for (b in buckets) {
                    if (b != null) addAll(b)
                }
            }
                .map { it.replace(htmlTagRegex, "").trim() }
                .filter { it.isNotBlank() && it.length <= 36 }
                .distinct()
                .take(45)
        }
        if (results.isNotEmpty()) {
            onlineSuggestCache.put(cacheKey, results)
        }
        results
    }

    suspend fun searchDoubanSuggest(query: String): List<VodItem> = withContext(Dispatchers.IO) {
        val encoded = URLEncoder.encode(query.trim(), "UTF-8")
        val url = "https://movie.douban.com/j/subject_suggest?q=$encoded"
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 10_000
            readTimeout = 12_000
            setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/126.0 Mobile Safari/537.36")
            setRequestProperty("Referer", "https://movie.douban.com/")
        }
        try {
            if (conn.responseCode !in 200..299) return@withContext emptyList()
            val text = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            val arr = JSONArray(text)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val title = o.optString("title").trim()
                    if (title.isEmpty()) continue
                    val year = o.optString("year").trim()
                    add(
                        VodItem(
                            vodId = "douban_${o.optString("id")}",
                            vodName = title,
                            vodPic = o.optString("img"),
                            vodRemarks = if (year.isNotBlank()) year else "豆瓣",
                            vodYear = year,
                            vodActor = o.optString("sub_title").trim(),
                            siteKey = "__douban_hot__",
                            siteName = "豆瓣搜索"
                        )
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        } finally {
            conn.disconnect()
        }
    }

    private fun appendQuery(baseUrl: String, query: String): String {
        val sep = if (baseUrl.contains("?")) "&" else "?"
        return "$baseUrl$sep$query"
    }

    private fun parseCategories(raw: String): List<VodCategory> {
        val t = raw.trim()
        if (t.isEmpty()) return emptyList()
        if (t.startsWith("{")) {
            return runCatching {
                val arr = JSONObject(t).optJSONArray("class") ?: return emptyList()
                buildList {
                    for (i in 0 until arr.length()) {
                        val o = arr.optJSONObject(i) ?: continue
                        val id = o.opt("type_id")?.toString().orEmpty()
                        val name = o.optString("type_name").trim()
                        if (id.isNotBlank() && name.isNotBlank()) {
                            add(VodCategory(typeId = id, typeName = name))
                        }
                    }
                }
            }.getOrDefault(emptyList())
        }
        if (t.startsWith("<")) {
            return runCatching {
                val factory = XmlPullParserFactory.newInstance()
                val parser = factory.newPullParser()
                parser.setInput(StringReader(t))
                val out = mutableListOf<VodCategory>()
                var event = parser.eventType
                while (event != XmlPullParser.END_DOCUMENT) {
                    if (event == XmlPullParser.START_TAG && parser.name == "ty") {
                        val id = parser.getAttributeValue(null, "id").orEmpty()
                        val name = parser.nextText().trim()
                        if (id.isNotBlank() && name.isNotBlank()) {
                            out.add(VodCategory(typeId = id, typeName = name))
                        }
                    }
                    event = parser.next()
                }
                out
            }.getOrDefault(emptyList())
        }
        return emptyList()
    }

    private fun parseVodList(raw: String, site: TvBoxSite): List<VodItem> {
        var t = raw.trim().trimStart('\uFEFF')
        if (t.isEmpty()) return emptyList()
        val braceIdx = t.indexOf('{')
        if (braceIdx in 1..64 && (t.indexOf('<') !in 0 until braceIdx)) {
            t = t.substring(braceIdx)
        }
        if (t.startsWith("{")) {
            return runCatching {
                val root = JSONObject(t)
                val arr = root.optJSONArray("list")
                    ?: root.optJSONObject("data")?.optJSONArray("list")
                    ?: return emptyList()
                buildList {
                    for (i in 0 until arr.length()) {
                        val o = arr.optJSONObject(i) ?: continue
                        add(jsonToVodItem(o, site))
                    }
                }
            }.getOrDefault(emptyList())
        }
        if (t.startsWith("<")) {
            return runCatching {
                parseXmlVodList(t, site, includePlayLines = false).map { it.item }
            }.getOrDefault(emptyList())
        }
        return emptyList()
    }

    private fun jsonToVodItem(o: JSONObject, site: TvBoxSite): VodItem {
        return VodItem(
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
    }

    private fun parseXmlVodList(xml: String, site: TvBoxSite, includePlayLines: Boolean): List<VodDetail> {
        val factory = XmlPullParserFactory.newInstance()
        val parser = factory.newPullParser()
        parser.setInput(StringReader(xml))
        val out = mutableListOf<VodDetail>()
        var id = ""
        var name = ""
        var pic = ""
        var remarks = ""
        var year = ""
        var area = ""
        var actor = ""
        var director = ""
        var des = ""
        var type = ""
        var inVideo = false
        val playFlags = mutableListOf<String>()
        val playUrls = mutableListOf<String>()

        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> {
                    when (parser.name) {
                        "video" -> {
                            inVideo = true
                            id = ""; name = ""; pic = ""; remarks = ""; year = ""
                            area = ""; actor = ""; director = ""; des = ""; type = ""
                            playFlags.clear(); playUrls.clear()
                        }
                        "id" -> if (inVideo) id = parser.nextText().trim()
                        "name" -> if (inVideo) name = parser.nextText().trim()
                        "pic" -> if (inVideo) pic = parser.nextText().trim()
                        "note" -> if (inVideo) remarks = parser.nextText().trim()
                        "year" -> if (inVideo) year = parser.nextText().trim()
                        "area" -> if (inVideo) area = parser.nextText().trim()
                        "actor" -> if (inVideo) actor = parser.nextText().trim()
                        "director" -> if (inVideo) director = parser.nextText().trim()
                        "des" -> if (inVideo) des = parser.nextText().replace(Regex("<[^>]+>"), "").trim()
                        "type" -> if (inVideo) type = parser.nextText().trim()
                        "dd" -> if (inVideo && includePlayLines) {
                            val flag = parser.getAttributeValue(null, "flag").orEmpty().ifBlank { "线路${playFlags.size + 1}" }
                            val body = parser.nextText().trim()
                            playFlags.add(flag)
                            playUrls.add(body)
                        }
                    }
                }
                XmlPullParser.END_TAG -> {
                    if (parser.name == "video" && inVideo) {
                        inVideo = false
                        val item = VodItem(
                            vodId = id,
                            vodName = name,
                            vodPic = pic,
                            vodRemarks = remarks,
                            vodYear = year,
                            vodArea = area,
                            vodActor = actor,
                            vodDirector = director,
                            vodContent = des,
                            typeName = type,
                            siteKey = site.key,
                            siteName = site.name,
                            siteApi = site.effectiveApi
                        )
                        val lines = if (includePlayLines) {
                            playFlags.indices.mapNotNull { idx ->
                                val eps = parseEpisodeList(playUrls[idx])
                                if (eps.isEmpty()) null else VodPlayLine(flag = playFlags[idx], episodes = eps)
                            }
                        } else emptyList()
                        out.add(VodDetail(item = item, playLines = lines))
                    }
                }
            }
            event = parser.next()
        }
        return out
    }

    private fun parsePlayLines(playFrom: String, playUrl: String): List<VodPlayLine> {
        if (playUrl.isBlank()) return emptyList()
        val flags = playFrom.split("$$$")
        val urlGroups = playUrl.split("$$$")
        return urlGroups.indices.mapNotNull { idx ->
            val flag = flags.getOrNull(idx)?.trim().orEmpty().ifBlank { "线路 ${idx + 1}" }
            val eps = parseEpisodeList(urlGroups[idx])
            if (eps.isEmpty()) null else VodPlayLine(flag = flag, episodes = eps)
        }
    }

    private fun extractEpisodeSortKey(name: String): Int {
        val trimmed = name.trim()
        val m1 = Regex("(?:第\\s*0*(\\d+)\\s*[集话期部]|^0*(\\d+)(?:\\s*[集话期])?$|ep\\s*0*(\\d+))", RegexOption.IGNORE_CASE).find(trimmed)
        if (m1 != null) {
            val numStr = m1.groupValues.drop(1).firstOrNull { it.isNotEmpty() }
            numStr?.toIntOrNull()?.let { return it }
        }
        val cleaned = trimmed.replace(Regex("\\b(4k|2k|1080p|720p|480p|2160p)\\b", RegexOption.IGNORE_CASE), "")
        val m2 = Regex("(\\d+)").find(cleaned)
        return m2?.groupValues?.getOrNull(1)?.toIntOrNull() ?: Int.MAX_VALUE
    }

    private fun parseEpisodeList(rawGroup: String): List<VodEpisode> {
        val list = rawGroup.split('#').mapNotNull { entry ->
            val trimmed = entry.trim()
            if (trimmed.isEmpty()) return@mapNotNull null
            val parts = trimmed.split('$', limit = 2)
            if (parts.size == 2) {
                VodEpisode(name = parts[0].trim().ifBlank { "正片" }, url = parts[1].trim())
            } else {
                VodEpisode(name = "正片", url = trimmed)
            }
        }.filter { it.url.isNotBlank() }
        if (list.size <= 1) return list
        return list.withIndex()
            .sortedWith(compareBy<IndexedValue<VodEpisode>>({ extractEpisodeSortKey(it.value.name) }, { it.index }))
            .map { it.value }
    }

    // ==================== 观看历史 ====================

    data class SeriesLastProgress(
        val episodeIndex: Int,
        val episodeName: String,
        val positionMs: Long,
        val updatedAtMs: Long
    )

    private fun parseSimpleSeasonOrPartNum(raw: String): Int? {
        val s = raw.trim()
        s.toIntOrNull()?.takeIf { it > 0 }?.let { return it }
        val map = mapOf(
            '零' to 0, '一' to 1, '二' to 2, '两' to 2, '三' to 3, '四' to 4,
            '五' to 5, '六' to 6, '七' to 7, '八' to 8, '九' to 9
        )
        if (s == "十") return 10
        if (s.contains('十')) {
            val parts = s.split('十', limit = 2)
            val tens = if (parts[0].isEmpty()) 1 else (map[parts[0].first()] ?: return null)
            val ones = if (parts[1].isEmpty()) 0 else (map[parts[1].first()] ?: return null)
            return tens * 10 + ones
        }
        return if (s.length == 1) map[s[0]] else null
    }

    fun normalizeVodTitleForProgress(raw: String): String {
        var t = raw.trim()
        if (t.isEmpty()) return ""
        // 去掉非分季/分部括号标签（如 【4K】、(2024)、[国语]），保留 (第二季)/(第二部) 等分部标识
        t = RE_BRACKET_TAG.replace(t) { m ->
            val inner = m.groupValues[1].trim()
            if (RE_SEASON_OR_PART_BRACKET.matches(inner)) " $inner " else " "
        }
        // 循环剥离末尾清晰度/编码/语种/年份后缀（避免“剧名.2024.4K.H265”无法去重），但保留片名本身就是年份的情况
        repeat(6) {
            val next = t.replace(RE_TRAILING_TECH, "").trim()
            val next2 = if (next.length > 4) next.replace(RE_TRAILING_YEAR, "").trim() else next
            if (next2 == t) return@repeat
            t = next2
        }
        // 统一分季与分部表达（如“第二季”/“第2季”/“Season 2”/“S02”统一为“第2季”，“第二部”/“第2部”统一为“第2部”），确保不同季/部不会被错误合并
        t = RE_CN_SEASON_PART.replace(t) { m ->
            val n = parseSimpleSeasonOrPartNum(m.groupValues[1])
            if (n != null) "第${n}${m.groupValues[2]}" else m.value
        }
        t = RE_EN_SEASON.replace(t) { m ->
            val n = m.groupValues[1].toIntOrNull()
            if (n != null && n > 0) " 第${n}季" else m.value
        }
        t = RE_S_SEASON.replace(t) { m ->
            val n = m.groupValues[1].toIntOrNull()
            if (n != null && n > 0) " 第${n}季" else m.value
        }
        // 去掉空格与标点符号，保证不同站点同片名（如《庆余年：第二季》与《庆余年 第二季》）一致
        t = t.replace(RE_TITLE_PUNCT, "")
        return t.lowercase(Locale.ROOT)
    }

    fun normalizeEpisodeKeyForProgress(episodeName: String): String {
        val cleanRaw = episodeName.trim().lowercase(Locale.ROOT)
        if (cleanRaw.isBlank()) return ""
        // 去掉常见视频文件后缀，避免后缀或版本号干扰集号提取
        val clean = cleanRaw.replace(Regex("""\.(?:mp4|mkv|avi|ts|m2ts|mov|flv|wmv|webm|rmvb|iso|mpg|mpeg|m4v)$"""), "").trim()
        if (clean.isBlank()) return ""
        // 先直接从原始名匹配明确集号（支持 S01E14 / S01E14v2 / S01E14.1080p / EP14 / 第14集）
        val sxeMatch = Regex("""(?i)(?:^|[^a-z0-9])s\d{1,2}[\s._-]*e(\d{1,4})(?:v\d+)?(?=$|[^0-9])""").find(clean)
        if (sxeMatch != null) {
            val epNum = sxeMatch.groupValues[1].toIntOrNull()
            if (epNum != null) return "ep_$epNum"
        }
        val withoutTech = clean
            .replace(Regex("""(?i)(?:2160p|1080p|720p|480p|360p|4k|8k|h\.?265|h\.?264|x265|x264|hevc|avc|av1|vp9|hdr10\+?|hdr|dolby|dovi|dv|60fps|120fps|30fps|24fps|10bit|8bit|aac|ddp|dd\+|dd|ac3|eac3|flac|dts|atmos|truehd|opus|mp3|pcm|web-?dl|webrip|bluray|bdrip|remux|hdrip|dvdrip|hdtv|chs|cht|eng|sub|mp4|mkv)"""), " ")
            .replace(Regex("""(?i)\b[257]\.[01]\b"""), " ")
            .replace(Regex("""(?i)(?:第\s*\d{1,2}\s*季|season\s*\d{1,2}|\bs\d{1,2}(?=\s*e|\b)|\b(?:19|20)\d{2}\b)"""), " ")
        val explicit = Regex("""(?:第\s*(\d{1,4})\s*[集期话]|(?:^|[^a-z])(?:ep|e)[\s._-]*(\d{1,4})(?:v\d+)?(?=$|[^0-9]))""").find(withoutTech)
        val explicitNum = explicit?.groupValues?.drop(1)?.firstOrNull { it.isNotEmpty() }?.toIntOrNull()
        if (explicitNum != null) return "ep_$explicitNum"
        val nums = Regex("""\d{1,4}""").findAll(withoutTech).mapNotNull { it.value.toIntOrNull() }.toList()
        return if (nums.size == 1) "ep_${nums[0]}" else clean
    }

    fun clearEpisodeProgress(vodName: String, episodeName: String, episodeIndex: Int) {
        val normTitle = normalizeVodTitleForProgress(vodName)
        if (normTitle.isBlank()) return
        val cleanEp = episodeName.trim().lowercase(Locale.ROOT)
        val normEpKey = normalizeEpisodeKeyForProgress(episodeName)
        runCatching {
            val raw = prefs.getString("tvbox_episode_progress_map", null) ?: return@runCatching
            val obj = JSONObject(raw)
            obj.remove("$normTitle::idx::$episodeIndex")
            if (cleanEp.isNotBlank()) obj.remove("$normTitle::name::$cleanEp")
            if (normEpKey.isNotBlank()) obj.remove("$normTitle::ep::$normEpKey")
            prefs.edit().putString("tvbox_episode_progress_map", obj.toString()).apply()
        }
    }

    fun saveEpisodeProgress(vodName: String, episodeName: String, episodeIndex: Int, positionMs: Long, durationMs: Long = 0L) {
        val normTitle = normalizeVodTitleForProgress(vodName)
        if (normTitle.isBlank()) return
        // 若该集已播放到最后 20 秒内，视为已看完，清除该集断点以免下次再点开直接跳到片尾触发连环切集
        if (durationMs > 60_000L && positionMs >= durationMs - 20_000L) {
            clearEpisodeProgress(vodName, episodeName, episodeIndex)
            return
        }
        if (positionMs < 3000L) return
        val cleanEp = episodeName.trim().lowercase(Locale.ROOT)
        val normEpKey = normalizeEpisodeKeyForProgress(episodeName)
        val now = System.currentTimeMillis()
        runCatching {
            val raw = prefs.getString("tvbox_episode_progress_map", null)
            val obj = if (!raw.isNullOrBlank()) JSONObject(raw) else JSONObject()
            obj.put("$normTitle::idx::$episodeIndex", positionMs)
            if (cleanEp.isNotBlank()) {
                obj.put("$normTitle::name::$cleanEp", positionMs)
            }
            if (normEpKey.isNotBlank()) {
                obj.put("$normTitle::ep::$normEpKey", positionMs)
            }
            while (obj.length() > 1200) {
                val firstKey = obj.keys().next()
                obj.remove(firstKey)
            }
            val rawLast = prefs.getString("tvbox_series_last_progress_map", null)
            val lastObj = if (!rawLast.isNullOrBlank()) JSONObject(rawLast) else JSONObject()
            lastObj.put(normTitle, JSONObject().apply {
                put("episodeIndex", episodeIndex)
                put("episodeName", episodeName.trim())
                put("positionMs", positionMs)
                put("updatedAtMs", now)
            })
            while (lastObj.length() > 300) {
                val firstKey = lastObj.keys().next()
                lastObj.remove(firstKey)
            }
            prefs.edit()
                .putString("tvbox_episode_progress_map", obj.toString())
                .putString("tvbox_series_last_progress_map", lastObj.toString())
                .apply()
        }
    }

    fun findLastSeriesProgress(vodName: String): SeriesLastProgress? {
        val normTitle = normalizeVodTitleForProgress(vodName)
        if (normTitle.isBlank()) return null
        val fromMap = runCatching {
            val rawLast = prefs.getString("tvbox_series_last_progress_map", null) ?: return@runCatching null
            val o = JSONObject(rawLast).optJSONObject(normTitle) ?: return@runCatching null
            val pos = o.optLong("positionMs", 0L)
            val epIdx = o.optInt("episodeIndex", 0)
            val epName = o.optString("episodeName", "")
            val updatedAt = o.optLong("updatedAtMs", 0L)
            if (pos > 3000L || epIdx > 0 || epName.isNotBlank()) {
                SeriesLastProgress(epIdx, epName, pos, updatedAt)
            } else null
        }.getOrNull()
        val fromHistory = getWatchHistory()
            .firstOrNull { h ->
                normalizeVodTitleForProgress(h.vodName) == normTitle &&
                    (h.positionMs > 3000L || h.episodeIndex > 0 || h.episodeName.isNotBlank())
            }
            ?.let { h ->
                SeriesLastProgress(h.episodeIndex, h.episodeName, h.positionMs, h.updatedAtMs)
            }
        return when {
            fromMap != null && fromHistory != null ->
                if (fromHistory.updatedAtMs >= fromMap.updatedAtMs) fromHistory else fromMap
            else -> fromMap ?: fromHistory
        }
    }

    fun findSavedEpisodePosition(vodName: String, episodeName: String, episodeIndex: Int): Long {
        val normTitle = normalizeVodTitleForProgress(vodName)
        if (normTitle.isBlank()) return 0L
        val cleanEp = episodeName.trim().lowercase(Locale.ROOT)
        val normEpKey = normalizeEpisodeKeyForProgress(episodeName)
        val fromMap = runCatching {
            val raw = prefs.getString("tvbox_episode_progress_map", null) ?: return@runCatching 0L
            val obj = JSONObject(raw)
            val byName = if (cleanEp.isNotBlank()) obj.optLong("$normTitle::name::$cleanEp", 0L) else 0L
            if (byName > 3000L) return@runCatching byName
            val byEpKey = if (normEpKey.isNotBlank()) obj.optLong("$normTitle::ep::$normEpKey", 0L) else 0L
            if (byEpKey > 3000L) return@runCatching byEpKey
            obj.optLong("$normTitle::idx::$episodeIndex", 0L)
        }.getOrDefault(0L)
        if (fromMap > 3000L) return fromMap
        return getWatchHistory()
            .firstOrNull { h ->
                normalizeVodTitleForProgress(h.vodName) == normTitle &&
                    (h.episodeIndex == episodeIndex ||
                        (cleanEp.isNotBlank() && h.episodeName.trim().lowercase(Locale.ROOT) == cleanEp) ||
                        (normEpKey.isNotBlank() && normalizeEpisodeKeyForProgress(h.episodeName) == normEpKey)) &&
                    h.positionMs > 3000L
            }
            ?.positionMs ?: 0L
    }

    private fun openListHistoryDedupKey(vodId: String): String {
        val clean = vodId.trim().replace(RE_MULTI_SLASH, "/")
        val hasVideoExt = RE_VIDEO_EXT.containsMatchIn(clean)
        val folder = if (hasVideoExt) clean.substringBeforeLast('/') else clean
        return folder.trimEnd('/').ifBlank { "/" }
    }

    private fun watchHistoryDedupKey(item: TvBoxWatchHistory): String {
        var effectiveTitle = item.vodName.trim()
        // OpenList 若位于“剧名/S02”或“剧名/第二季”子目录，补充子目录里的分季/分部信息，确保同片跨站去重且不同季/部独立保留
        if (item.siteKey == "__openlist__" && item.vodId.contains('/')) {
            val folder = openListHistoryDedupKey(item.vodId)
            val parts = folder.split('/').map { it.trim() }.filter { it.isNotBlank() }
            val lastPart = parts.lastOrNull().orEmpty()
            val hasSeasonAlready = RE_HAS_SEASON.containsMatchIn(effectiveTitle)
            if (effectiveTitle.isBlank()) {
                val baseDir = parts.lastOrNull { !RE_OL_SEASON_DIR.matches(it) } ?: lastPart
                effectiveTitle = if (RE_OL_SEASON_DIR.matches(lastPart) && lastPart != baseDir) "$baseDir $lastPart" else baseDir
            } else if (RE_OL_SEASON_DIR.matches(lastPart) && !hasSeasonAlready) {
                effectiveTitle = "$effectiveTitle $lastPart"
            }
        }
        val normTitle = normalizeVodTitleForProgress(effectiveTitle)
        return when {
            normTitle.isNotBlank() ->
                "title|$normTitle"
            item.siteKey == "__openlist__" && item.vodId.contains('/') ->
                "__openlist__|${openListHistoryDedupKey(item.vodId)}"
            else ->
                "${item.siteKey}|${item.vodId}"
        }
    }

    private val historyLock = Any()

    fun getWatchHistory(): List<TvBoxWatchHistory> = synchronized(historyLock) {
        val raw = prefs.getString(KEY_HISTORY, null).orEmpty()
        if (raw.isBlank()) return@synchronized emptyList()
        runCatching {
            val arr = JSONArray(raw)
            val list = buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    add(
                        TvBoxWatchHistory(
                            siteKey = o.optString("siteKey"),
                            siteName = o.optString("siteName"),
                            vodId = o.optString("vodId"),
                            vodName = o.optString("vodName"),
                            vodPic = o.optString("vodPic"),
                            episodeName = o.optString("episodeName"),
                            lineIndex = o.optInt("lineIndex", 0),
                            episodeIndex = o.optInt("episodeIndex", 0),
                            positionMs = o.optLong("positionMs", 0L),
                            updatedAtMs = o.optLong("updatedAtMs", 0L)
                        )
                    )
                }
            }.sortedByDescending { it.updatedAtMs }
            val seen = HashSet<String>()
            list.filter { seen.add(watchHistoryDedupKey(it)) }
        }.getOrDefault(emptyList())
    }

    fun saveWatchHistory(record: TvBoxWatchHistory) {
        synchronized(historyLock) {
        val newKey = watchHistoryDedupKey(record)
        val currentList = getWatchHistory()
        val prevSame = currentList.firstOrNull { watchHistoryDedupKey(it) == newKey }
        if (prevSame != null && prevSame.updatedAtMs > record.updatedAtMs) {
            return@synchronized
        }
        val existing = currentList.filterNot { watchHistoryDedupKey(it) == newKey }
        val updated = (listOf(record) + existing).take(60)
        val arr = JSONArray()
        updated.forEach { r ->
            arr.put(JSONObject().apply {
                put("siteKey", r.siteKey)
                put("siteName", r.siteName)
                put("vodId", r.vodId)
                put("vodName", r.vodName)
                put("vodPic", r.vodPic)
                put("episodeName", r.episodeName)
                put("lineIndex", r.lineIndex)
                put("episodeIndex", r.episodeIndex)
                put("positionMs", r.positionMs)
                put("updatedAtMs", r.updatedAtMs)
            })
        }
        val normTitle = normalizeVodTitleForProgress(record.vodName)
        val editor = prefs.edit().putString(KEY_HISTORY, arr.toString())
        if (normTitle.isNotBlank() && (record.positionMs > 3000L || record.episodeIndex > 0 || record.episodeName.isNotBlank())) {
            runCatching {
                val rawLast = prefs.getString("tvbox_series_last_progress_map", null)
                val lastObj = if (!rawLast.isNullOrBlank()) JSONObject(rawLast) else JSONObject()
                lastObj.put(normTitle, JSONObject().apply {
                    put("episodeIndex", record.episodeIndex)
                    put("episodeName", record.episodeName.trim())
                    put("positionMs", record.positionMs)
                    put("updatedAtMs", record.updatedAtMs)
                })
                while (lastObj.length() > 300) {
                    val firstKey = lastObj.keys().next()
                    lastObj.remove(firstKey)
                }
                editor.putString("tvbox_series_last_progress_map", lastObj.toString())
            }
        }
            editor.commit()
        }
    }

    fun updateWatchHistoryPic(siteKey: String, vodId: String, vodPic: String): List<TvBoxWatchHistory> = synchronized(historyLock) {
        if (vodPic.isBlank()) return@synchronized getWatchHistory()
        val current = getWatchHistory()
        var changed = false
        val updated = current.map { r ->
            if (r.siteKey == siteKey && r.vodId == vodId && r.vodPic != vodPic) {
                changed = true
                r.copy(vodPic = vodPic)
            } else {
                r
            }
        }
        if (!changed) return@synchronized current
        val arr = JSONArray()
        updated.forEach { r ->
            arr.put(JSONObject().apply {
                put("siteKey", r.siteKey)
                put("siteName", r.siteName)
                put("vodId", r.vodId)
                put("vodName", r.vodName)
                put("vodPic", r.vodPic)
                put("episodeName", r.episodeName)
                put("lineIndex", r.lineIndex)
                put("episodeIndex", r.episodeIndex)
                put("positionMs", r.positionMs)
                put("updatedAtMs", r.updatedAtMs)
            })
        }
        prefs.edit().putString(KEY_HISTORY, arr.toString()).commit()
        updated
    }

    fun removeWatchHistoryItem(siteKey: String, vodId: String): List<TvBoxWatchHistory> = synchronized(historyLock) {
        val updated = getWatchHistory().filterNot { it.siteKey == siteKey && it.vodId == vodId }
        val arr = JSONArray()
        updated.forEach { r ->
            arr.put(JSONObject().apply {
                put("siteKey", r.siteKey)
                put("siteName", r.siteName)
                put("vodId", r.vodId)
                put("vodName", r.vodName)
                put("vodPic", r.vodPic)
                put("episodeName", r.episodeName)
                put("lineIndex", r.lineIndex)
                put("episodeIndex", r.episodeIndex)
                put("positionMs", r.positionMs)
                put("updatedAtMs", r.updatedAtMs)
            })
        }
        prefs.edit().putString(KEY_HISTORY, arr.toString()).commit()
        updated
    }

    fun clearWatchHistory() {
        synchronized(historyLock) {
            prefs.edit().remove(KEY_HISTORY).commit()
        }
    }
}
