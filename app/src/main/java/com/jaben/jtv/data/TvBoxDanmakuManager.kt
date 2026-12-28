package com.jaben.jtv.data

import android.content.Context
import java.io.File
import java.security.MessageDigest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale
import java.util.UUID

/**
 * 管理 LogVar (danmu_api) 弹幕源与弹幕匹配/拉取。
 * 内置默认弹幕源地址采用字节混淆存储，不在 UI、本地存储、日志或错误提示中暴露真实地址。
 */
class TvBoxDanmakuManager(context: Context) {

    private val appContext = context.applicationContext
    private val prefs = context.getSharedPreferences("jools_tvbox_danmaku", Context.MODE_PRIVATE)

    companion object {
        const val BUILTIN_SOURCE_ID = "builtin_default_danmaku"
        private const val KEY_CUSTOM_SOURCES = "custom_danmaku_sources"
        private const val KEY_SOURCE_ORDER = "danmaku_source_order"
        private const val KEY_ACTIVE_SOURCE_ID = "active_danmaku_source_id"
        private const val KEY_SETTINGS = "danmaku_settings"
        private const val KEY_SERIES_OFFSETS = "danmaku_series_offsets"
        private const val KEY_SERIES_ANIME_BINDINGS = "danmaku_series_anime_bindings"

        // XOR-obfuscated bytes so the real default endpoint is never stored or displayed in plaintext
        private const val SECRET_KEY = 0x5A
        private val SECRET_BYTES = intArrayOf(
            50, 46, 46, 42, 96, 117, 117, 107, 110, 108, 116, 111, 108, 116, 107, 111,
            105, 116, 107, 108, 104, 96, 99, 105, 104, 107, 117, 108, 106, 105, 111, 98,
            99, 110, 98, 107
        )

        private fun decodeBuiltinUrl(): String {
            val sb = StringBuilder(SECRET_BYTES.size)
            for (b in SECRET_BYTES) {
                sb.append((b xor SECRET_KEY).toChar())
            }
            return sb.toString()
        }
    }

    fun getSources(): List<DanmakuSource> {
        val builtin = DanmakuSource(
            id = BUILTIN_SOURCE_ID,
            name = "默认弹幕源",
            url = "", // 故意留空，界面永远不展示真实地址
            isBuiltinHidden = true
        )
        val raw = prefs.getString(KEY_CUSTOM_SOURCES, null).orEmpty()
        if (raw.isBlank()) return listOf(builtin)
        val customs = runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val id = obj.optString("id")
                    val name = obj.optString("name")
                    val url = obj.optString("url")
                    if (id.isNotBlank() && url.isNotBlank()) {
                        add(DanmakuSource(id = id, name = name.ifBlank { "自定义弹幕源" }, url = url, isBuiltinHidden = false))
                    }
                }
            }
        }.getOrDefault(emptyList())
        val all = listOf(builtin) + customs
        val orderRaw = prefs.getString(KEY_SOURCE_ORDER, null).orEmpty()
        if (orderRaw.isBlank()) return all
        val orderIds = runCatching {
            val arr = JSONArray(orderRaw)
            buildList { for (i in 0 until arr.length()) add(arr.optString(i)) }
        }.getOrDefault(emptyList())
        if (orderIds.isEmpty()) return all
        val byId = all.associateBy { it.id }
        return orderIds.mapNotNull { byId[it] } + all.filter { it.id !in orderIds }
    }

    fun saveSourceOrder(orderedIds: List<String>) {
        val arr = JSONArray()
        orderedIds.forEach { arr.put(it) }
        prefs.edit().putString(KEY_SOURCE_ORDER, arr.toString()).apply()
    }

    fun getActiveSourceId(): String {
        val saved = prefs.getString(KEY_ACTIVE_SOURCE_ID, BUILTIN_SOURCE_ID).orEmpty()
        val all = getSources()
        return if (all.any { it.id == saved }) saved else BUILTIN_SOURCE_ID
    }

    fun setActiveSourceId(id: String) {
        prefs.edit().putString(KEY_ACTIVE_SOURCE_ID, id).apply()
    }

    fun addCustomSource(name: String, url: String): DanmakuSource {
        val cleanUrl = url.trim().trimEnd('/')
        val cleanName = name.trim().ifBlank { "自定义弹幕源" }
        val item = DanmakuSource(
            id = "dm_${UUID.randomUUID()}",
            name = cleanName,
            url = cleanUrl,
            isBuiltinHidden = false
        )
        val current = getSources().filter { !it.isBuiltinHidden } + item
        saveCustomSources(current)
        setActiveSourceId(item.id)
        return item
    }

    fun updateCustomSource(id: String, name: String, url: String) {
        if (id == BUILTIN_SOURCE_ID) return
        val cleanUrl = url.trim()
        if (cleanUrl.isEmpty()) return
        val updated = getSources().filter { !it.isBuiltinHidden }.map { src ->
            if (src.id == id) src.copy(name = name.trim().ifBlank { src.name }, url = cleanUrl) else src
        }
        saveCustomSources(updated)
    }

    fun deleteCustomSource(id: String) {
        if (id == BUILTIN_SOURCE_ID) return
        val remaining = getSources().filter { !it.isBuiltinHidden && it.id != id }
        saveCustomSources(remaining)
        if (getActiveSourceId() == id) {
            setActiveSourceId(BUILTIN_SOURCE_ID)
        }
    }

    private fun saveCustomSources(list: List<DanmakuSource>) {
        val arr = JSONArray()
        list.forEach { src ->
            arr.put(JSONObject().apply {
                put("id", src.id)
                put("name", src.name)
                put("url", src.url)
            })
        }
        prefs.edit().putString(KEY_CUSTOM_SOURCES, arr.toString()).apply()
    }

    fun getSettings(): DanmakuSettings {
        val raw = prefs.getString(KEY_SETTINGS, null) ?: return DanmakuSettings()
        return runCatching {
            val obj = JSONObject(raw)
            DanmakuSettings(
                enabled = obj.optBoolean("enabled", true),
                opacity = obj.optDouble("opacity", 0.85).toFloat().coerceIn(0.2f, 1.0f),
                fontSizeSp = obj.optDouble("fontSizeSp", 16.0).toFloat().coerceIn(12f, 26f),
                areaFraction = obj.optDouble("areaFraction", 0.20).toFloat().coerceIn(0.10f, 1.0f),
                speedFactor = obj.optDouble("speedFactor", 1.0).toFloat().coerceIn(0.1f, 2.0f),
                offsetSec = obj.optDouble("offsetSec", 0.0).toFloat().coerceIn(-210f, 210f),
                preventOverlap = obj.optBoolean("preventOverlap", true),
                maxCount = obj.optInt("maxCount", 30).coerceIn(0, 120)
            )
        }.getOrDefault(DanmakuSettings())
    }

    private fun normalizeSeriesOffsetKey(vodTitle: String): String {
        var t = vodTitle.trim()
            .replace(Regex("[（(\\[【].*?[）)\\]】]"), " ")
        val trailingTech = Regex("(?i)[\\s._-]+(?:8k|4k|2k|2160p|1080p|720p|480p|hd|bd|tc|ts|web-?dl|webrip|bluray|bdrip|remux|h\\.?265|h\\.?264|x265|x264|hevc|av1|hdr10\\+?|hdr|10bit|8bit|60fps|120fps|臻彩|杜比|高码|国语|粤语|中字|双语|未删减|完整版|全集|完结)$")
        val trailingYear = Regex("[\\s._-]+(?:19|20)\\d{2}$")
        repeat(5) {
            val n1 = t.replace(trailingTech, "").trim()
            val n2 = if (n1.length > 4) n1.replace(trailingYear, "").trim() else n1
            if (n2 == t) return@repeat
            t = n2
        }
        return t.lowercase(Locale.ROOT)
            .replace(Regex("[\\s\\p{P}·：:]+"), "")
            .trim()
    }

    private fun legacySeriesOffsetKey(vodTitle: String): String =
        vodTitle.replace(Regex("[（(\\[【].*?[）)\\]】]"), "")
            .lowercase(Locale.ROOT)
            .replace(Regex("[\\s\\p{P}·：:]+"), "")
            .trim()

    fun getSeriesOffsetSec(vodTitle: String): Float {
        val key = normalizeSeriesOffsetKey(vodTitle)
        if (key.isEmpty()) return 0f
        val raw = prefs.getString(KEY_SERIES_OFFSETS, null) ?: return 0f
        return runCatching {
            val obj = JSONObject(raw)
            if (obj.has(key)) obj.optDouble(key, 0.0).toFloat().coerceIn(-210f, 210f) else 0f
        }.getOrDefault(0f)
    }

    fun saveSeriesOffsetSec(vodTitle: String, offsetSec: Float) {
        val key = normalizeSeriesOffsetKey(vodTitle)
        if (key.isEmpty()) return
        val clamped = offsetSec.coerceIn(-210f, 210f)
        val obj = runCatching {
            JSONObject(prefs.getString(KEY_SERIES_OFFSETS, null) ?: "{}")
        }.getOrElse { JSONObject() }
        if (kotlin.math.abs(clamped) < 0.01f) {
            obj.remove(key)
        } else {
            obj.put(key, clamped.toDouble())
        }
        while (obj.length() > 200) {
            val firstKey = obj.keys().asSequence().firstOrNull() ?: break
            obj.remove(firstKey)
        }
        prefs.edit().putString(KEY_SERIES_OFFSETS, obj.toString()).apply()
    }

    /**
     * 根据弹幕中的「空降/正片/指路」时间点或前 4 分钟密度突变，估算原片片头结束时间（秒）
     */
    fun detectDanmakuIntroEndSec(comments: List<DanmakuComment>): Int? {
        if (comments.size < 30) return null
        val early = comments.filter { it.timeSec in 5f..220f }
        if (early.isEmpty()) return null
        val markerRegex = Regex("(?:空降|指路|正片|跳过片头|片头结束)[^0-9]{0,6}(\\d{1,2})[:：分](\\d{2})")
        val votes = mutableListOf<Int>()
        for (c in early) {
            if (c.timeSec > 180f) break
            val m = markerRegex.find(c.text) ?: continue
            val min = m.groupValues[1].toIntOrNull() ?: continue
            val sec = m.groupValues[2].toIntOrNull() ?: continue
            val total = min * 60 + sec
            if (total in 45..210) votes.add(((total + 2) / 5) * 5)
        }
        if (votes.isNotEmpty()) {
            return votes.groupingBy { it }.eachCount().maxByOrNull { it.value }?.key
        }
        // 密度法：按 10s 分桶，寻找 40s~180s 内由低谷跃升至主线高密度的边界
        val buckets = IntArray(22)
        for (c in early) {
            val b = (c.timeSec / 10f).toInt().coerceIn(0, 21)
            buckets[b]++
        }
        var bestBucket = -1
        var bestRatio = 0f
        for (b in 5..17) {
            val prevAvg = ((buckets[b - 1] + buckets[b - 2]) / 2f).coerceAtLeast(1f)
            val curAvg = (buckets[b] + buckets[b + 1]) / 2f
            val ratio = curAvg / prevAvg
            if (buckets[b] >= 8 && ratio >= 2.3f && ratio > bestRatio) {
                bestRatio = ratio
                bestBucket = b
            }
        }
        return if (bestBucket >= 5) bestBucket * 10 else null
    }

    fun saveSettings(s: DanmakuSettings) {
        val obj = JSONObject().apply {
            put("enabled", s.enabled)
            put("opacity", s.opacity.toDouble())
            put("fontSizeSp", s.fontSizeSp.toDouble())
            put("areaFraction", s.areaFraction.toDouble())
            put("speedFactor", s.speedFactor.toDouble())
            put("offsetSec", 0.0)
            put("preventOverlap", s.preventOverlap)
            put("maxCount", s.maxCount)
        }
        prefs.edit().putString(KEY_SETTINGS, obj.toString()).apply()
    }

    private fun resolveActiveBaseUrl(): Pair<String, Boolean> = resolveBaseUrlForSource(null)

    private fun resolveBaseUrlForSource(sourceIdOverride: String?): Pair<String, Boolean> {
        val targetId = sourceIdOverride?.takeIf { it.isNotBlank() } ?: getActiveSourceId()
        if (targetId == BUILTIN_SOURCE_ID) {
            return decodeBuiltinUrl().trimEnd('/') to true
        }
        val custom = getSources().firstOrNull { it.id == targetId && !it.isBuiltinHidden }
        return if (custom != null && custom.url.isNotBlank()) {
            custom.url.trimEnd('/') to false
        } else if (sourceIdOverride != null) {
            resolveBaseUrlForSource(null)
        } else {
            decodeBuiltinUrl().trimEnd('/') to true
        }
    }

    private fun buildEndpoint(baseUrl: String, path: String): String {
        val cleanBase = baseUrl.trimEnd('/')
        val cleanPath = if (path.startsWith("/")) path else "/$path"
        return if (cleanBase.endsWith("/api/v2") && cleanPath.startsWith("/api/v2")) {
            cleanBase.removeSuffix("/api/v2") + cleanPath
        } else {
            cleanBase + cleanPath
        }
    }

    private suspend fun httpGet(fullUrl: String, isHidden: Boolean): String = withContext(Dispatchers.IO) {
        val conn = (URL(fullUrl).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 12_000
            readTimeout = 20_000
            setRequestProperty("User-Agent", "Jools-TVBox/1.0")
            setRequestProperty("Accept", "application/json, text/plain, */*")
        }
        try {
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val body = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            if (code !in 200..299) {
                throw IllegalStateException(if (isHidden) "默认弹幕服务返回 HTTP $code" else "弹幕接口返回 HTTP $code")
            }
            body
        } catch (e: Exception) {
            if (isHidden) {
                throw IllegalStateException("默认弹幕服务连接失败，请检查网络或切换自定义弹幕源")
            }
            throw e
        } finally {
            conn.disconnect()
        }
    }

    private suspend fun httpPostJson(fullUrl: String, jsonBody: String, isHidden: Boolean): String = withContext(Dispatchers.IO) {
        val conn = (URL(fullUrl).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            doOutput = true
            connectTimeout = 12_000
            readTimeout = 20_000
            setRequestProperty("User-Agent", "Jools-TVBox/1.0")
            setRequestProperty("Content-Type", "application/json; charset=utf-8")
            setRequestProperty("Accept", "application/json")
        }
        try {
            conn.outputStream.use { os ->
                os.write(jsonBody.toByteArray(Charsets.UTF_8))
            }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val body = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            if (code !in 200..299) {
                throw IllegalStateException(if (isHidden) "默认弹幕服务返回 HTTP $code" else "弹幕接口返回 HTTP $code")
            }
            body
        } catch (e: Exception) {
            if (isHidden) {
                throw IllegalStateException("默认弹幕服务连接失败")
            }
            throw e
        } finally {
            conn.disconnect()
        }
    }

    private data class DanmakuCandidate(
        val episodeId: String,
        val label: String,
        val matchScore: Int
    )

    private fun parseCnOrArabicInt(raw: String): Int? {
        val s = raw.trim()
        s.toIntOrNull()?.let { return it }
        val digits = mapOf('零' to 0, '一' to 1, '二' to 2, '两' to 2, '三' to 3, '四' to 4, '五' to 5, '六' to 6, '七' to 7, '八' to 8, '九' to 9)
        if (s == "十") return 10
        if (s.length == 2 && s[0] == '十') {
            val u = digits[s[1]] ?: return null
            return 10 + u
        }
        if (s.length == 2 && s[1] == '十') {
            val t = digits[s[0]] ?: return null
            return t * 10
        }
        if (s.length == 3 && s[1] == '十') {
            val t = digits[s[0]] ?: return null
            val u = digits[s[2]] ?: return null
            return t * 10 + u
        }
        if (s.length == 1) return digits[s[0]]
        return null
    }

    private fun extractSeasonNumber(title: String): Int? {
        val t = title.trim()
        Regex("第\\s*([一二两三四五六七八九十0-9]+)\\s*[季部辑]").find(t)?.let { m ->
            parseCnOrArabicInt(m.groupValues[1])?.let { if (it in 1..30) return it }
        }
        Regex("(?:^|\\s|[^a-zA-Z])S0?([1-9][0-9]?)(?:$|\\s|E|[^0-9])", RegexOption.IGNORE_CASE).find(t)?.let { m ->
            m.groupValues[1].toIntOrNull()?.let { if (it in 1..30) return it }
        }
        Regex("Season\\s*([1-9][0-9]?)", RegexOption.IGNORE_CASE).find(t)?.let { m ->
            m.groupValues[1].toIntOrNull()?.let { if (it in 1..30) return it }
        }
        Regex("[\\u4e00-\\u9fa5a-zA-Z]\\s*([2-9]|1[0-9])$").find(t)?.let { m ->
            m.groupValues[1].toIntOrNull()?.let { return it }
        }
        return null
    }

    private fun stripSeasonTokens(title: String): String {
        return title
            .replace(Regex("第\\s*[一二两三四五六七八九十0-9]+\\s*[季部辑].*$"), "")
            .replace(Regex("(?:^|\\s)S0?[1-9][0-9]?\\b", RegexOption.IGNORE_CASE), " ")
            .replace(Regex("\\bSeason\\s*[1-9][0-9]?\\b", RegexOption.IGNORE_CASE), " ")
            .replace(Regex("([\\u4e00-\\u9fa5a-zA-Z])\\s*(?:[2-9]|1[0-9])$"), "$1")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    private fun normalizeTitleForMatch(title: String): String =
        title.lowercase(Locale.ROOT).replace(Regex("[\\s\\p{P}·：:]+"), "")

    private fun scoreTitleAndSeason(targetRaw: String, targetSeason: Int?, candAnimeTitle: String): Int {
        val targetBase = normalizeTitleForMatch(stripSeasonTokens(targetRaw))
        val candBase = normalizeTitleForMatch(stripSeasonTokens(candAnimeTitle))
        val candSeason = extractSeasonNumber(candAnimeTitle)

        var score = when {
            targetBase.isNotEmpty() && candBase == targetBase -> 1500
            targetBase.isNotEmpty() && (candBase.contains(targetBase) || targetBase.contains(candBase)) -> 700
            else -> -1200
        }
        score += when {
            targetSeason != null && candSeason == targetSeason -> 2200
            targetSeason == 1 && candSeason == null -> 1400
            targetSeason != null && targetSeason > 1 && candSeason == null -> -1600
            targetSeason != null && candSeason != null && candSeason != targetSeason -> -3200
            targetSeason == null && (candSeason == null || candSeason == 1) -> 900
            targetSeason == null && candSeason != null && candSeason > 1 -> -900
            else -> 0
        }
        return score
    }

    /**
     * 自动匹配并加载弹幕：结合剧名、季/部数与集数精确打分匹配，同匹配度下优先弹幕更丰富的一条
     */
    data class SeriesDanmakuBinding(
        val animeId: String,
        val animeTitle: String,
        val sourceId: String,
        val epDelta: Int,
        val indexDelta: Int = 0,
        val hasIndexDelta: Boolean = false,
        val lastVodEpisodeIndex: Int = -1,
        val lastPickedEpisodeId: String = "",
        val animeTypeDesc: String = "",
        val animeEpisodeCount: Int = 0
    )

    fun getSeriesDanmakuBinding(vodTitle: String): SeriesDanmakuBinding? {
        val key = normalizeSeriesOffsetKey(vodTitle)
        val legacyKey = legacySeriesOffsetKey(vodTitle)
        if (key.isEmpty() && legacyKey.isEmpty()) return null
        val raw = prefs.getString(KEY_SERIES_ANIME_BINDINGS, null) ?: return null
        return runCatching {
            val root = JSONObject(raw)
            val o = (if (key.isNotEmpty()) root.optJSONObject(key) else null)
                ?: (if (legacyKey.isNotEmpty() && legacyKey != key) root.optJSONObject(legacyKey) else null)
                ?: return null
            val animeId = o.optString("animeId").trim()
            val animeTitle = o.optString("animeTitle").trim()
            if (animeId.isEmpty() || animeTitle.isEmpty()) return null
            SeriesDanmakuBinding(
                animeId = animeId,
                animeTitle = animeTitle,
                sourceId = o.optString("sourceId").trim(),
                epDelta = o.optInt("epDelta", 0),
                indexDelta = o.optInt("indexDelta", 0),
                hasIndexDelta = o.has("indexDelta"),
                lastVodEpisodeIndex = o.optInt("lastVodEpisodeIndex", -1),
                lastPickedEpisodeId = o.optString("lastPickedEpisodeId", "").trim(),
                animeTypeDesc = o.optString("animeTypeDesc", "").trim(),
                animeEpisodeCount = o.optInt("animeEpisodeCount", 0)
            )
        }.getOrNull()
    }

    fun saveSeriesDanmakuBinding(
        vodTitle: String,
        animeId: String,
        animeTitle: String,
        pickedDanmakuEpNum: Int,
        vodEpisodeName: String,
        vodEpisodeIndex: Int,
        pickedDanmakuEpIndex: Int = -1,
        pickedEpisodeId: String = "",
        animeTypeDesc: String = "",
        animeEpisodeCount: Int = 0
    ) {
        val key = normalizeSeriesOffsetKey(vodTitle)
        if (key.isEmpty() || animeId.isBlank() || animeTitle.isBlank()) return
        val vodEpNum = extractEpisodeNumber(vodEpisodeName) ?: (vodEpisodeIndex + 1)
        val dmEpNum = if (pickedDanmakuEpNum > 0) pickedDanmakuEpNum else vodEpNum
        val delta = (dmEpNum - vodEpNum).coerceIn(-100, 100)
        val root = runCatching {
            JSONObject(prefs.getString(KEY_SERIES_ANIME_BINDINGS, null) ?: "{}")
        }.getOrElse { JSONObject() }
        root.put(key, JSONObject().apply {
            put("animeId", animeId.trim())
            put("animeTitle", animeTitle.trim())
            put("sourceId", prefs.getString(KEY_ACTIVE_SOURCE_ID, BUILTIN_SOURCE_ID).orEmpty())
            put("epDelta", delta)
            if (pickedDanmakuEpIndex >= 0 && vodEpisodeIndex >= 0) {
                put("indexDelta", (pickedDanmakuEpIndex - vodEpisodeIndex).coerceIn(-200, 200))
            }
            if (vodEpisodeIndex >= 0) {
                put("lastVodEpisodeIndex", vodEpisodeIndex)
            }
            if (pickedEpisodeId.isNotBlank()) {
                put("lastPickedEpisodeId", pickedEpisodeId.trim())
            }
            if (animeTypeDesc.isNotBlank()) {
                put("animeTypeDesc", animeTypeDesc.trim())
            }
            if (animeEpisodeCount > 0) {
                put("animeEpisodeCount", animeEpisodeCount)
            }
        })
        while (root.length() > 200) {
            val firstKey = root.keys().asSequence().firstOrNull() ?: break
            root.remove(firstKey)
        }
        prefs.edit().putString(KEY_SERIES_ANIME_BINDINGS, root.toString()).commit()
    }

    private fun updateBindingResolvedIds(
        vodTitle: String,
        newAnimeId: String,
        newPickedEpisodeId: String = "",
        newVodEpisodeIndex: Int = -1
    ) {
        val key = normalizeSeriesOffsetKey(vodTitle)
        val legacyKey = legacySeriesOffsetKey(vodTitle)
        if (key.isEmpty() || (newAnimeId.isBlank() && newPickedEpisodeId.isBlank())) return
        runCatching {
            val root = JSONObject(prefs.getString(KEY_SERIES_ANIME_BINDINGS, null) ?: return@runCatching)
            val targetKey = when {
                root.has(key) -> key
                legacyKey.isNotEmpty() && root.has(legacyKey) -> legacyKey
                else -> return@runCatching
            }
            val o = root.optJSONObject(targetKey) ?: return@runCatching
            if (newAnimeId.isNotBlank()) o.put("animeId", newAnimeId.trim())
            if (newPickedEpisodeId.isNotBlank()) {
                o.put("lastPickedEpisodeId", newPickedEpisodeId.trim())
            }
            if (newVodEpisodeIndex >= 0) {
                o.put("lastVodEpisodeIndex", newVodEpisodeIndex)
            }
            root.put(key, o)
            prefs.edit().putString(KEY_SERIES_ANIME_BINDINGS, root.toString()).commit()
        }
    }

    private fun bindingTitlesMatch(returnedTitle: String, boundTitle: String): Boolean {
        val a = returnedTitle.trim().lowercase(Locale.ROOT).replace(Regex("[\\s\\p{P}·：:]+"), "")
        val b = boundTitle.trim().lowercase(Locale.ROOT).replace(Regex("[\\s\\p{P}·：:]+"), "")
        if (a.isEmpty() || b.isEmpty()) return true
        return a == b || a.contains(b) || b.contains(a)
    }

    private suspend fun resolveEpisodesForBinding(
        vodTitle: String,
        binding: SeriesDanmakuBinding,
        boundSrc: String?
    ): Pair<List<DanmakuEpisodeResult>, Boolean> {
        // 1. 先按保存的 animeId 查询，并校验返回的剧名是否仍与绑定剧名一致（防止弹幕服务端重启/缓存刷新后 animeId 失效或张冠李戴）
        val direct = runCatching { getBangumiWithTitle(binding.animeId, boundSrc) }.getOrNull()
        if (direct != null && direct.second.isNotEmpty() && bindingTitlesMatch(direct.first, binding.animeTitle)) {
            return direct.second to false
        }
        // 2. animeId 已失效或指向了别的剧 -> 按绑定时记住的精确 animeTitle 重新搜索并定位同一条弹幕剧集
        val strippedBound = binding.animeTitle.replace(Regex("[（(\\[【].*?[）)\\]】]"), "").trim()
        val queries = listOf(binding.animeTitle.trim(), strippedBound, vodTitle.trim())
            .filter { it.isNotBlank() }
            .distinct()
        val foundAnimes = mutableListOf<DanmakuAnimeResult>()
        for (q in queries) {
            val list = runCatching { searchAnime(q, boundSrc) }.getOrDefault(emptyList())
            if (list.isNotEmpty()) {
                foundAnimes.addAll(list)
                if (list.any { it.title.trim().equals(binding.animeTitle.trim(), ignoreCase = true) }) break
            }
        }
        if (foundAnimes.isEmpty()) return emptyList<DanmakuEpisodeResult>() to true
        val normBound = binding.animeTitle.trim().lowercase(Locale.ROOT).replace(Regex("[\\s\\p{P}·：:]+"), "")
        val normBoundNoBracket = strippedBound.lowercase(Locale.ROOT).replace(Regex("[\\s\\p{P}·：:]+"), "")
        val bestAnime = foundAnimes.distinctBy { it.animeId }.maxByOrNull { cand ->
            var score = 0
            val ct = cand.title.trim()
            val normCand = ct.lowercase(Locale.ROOT).replace(Regex("[\\s\\p{P}·：:]+"), "")
            val normCandNoBracket = ct.replace(Regex("[（(\\[【].*?[）)\\]】]"), "").lowercase(Locale.ROOT).replace(Regex("[\\s\\p{P}·：:]+"), "")
            score += when {
                ct.equals(binding.animeTitle.trim(), ignoreCase = true) -> 10_000
                normCand == normBound -> 8_500
                normCandNoBracket.isNotEmpty() && normCandNoBracket == normBoundNoBracket -> 5_000
                normCand.contains(normBound) || normBound.contains(normCand) -> 3_000
                else -> -5_000
            }
            if (binding.animeTypeDesc.isNotBlank() && cand.typeDesc.trim().equals(binding.animeTypeDesc, ignoreCase = true)) {
                score += 1_500
            }
            if (binding.animeEpisodeCount > 0 && cand.episodeCount > 0) {
                val diff = kotlin.math.abs(cand.episodeCount - binding.animeEpisodeCount)
                score += (1_000 - diff * 40).coerceAtLeast(-500)
            }
            score
        } ?: return emptyList<DanmakuEpisodeResult>() to true
        if (!bindingTitlesMatch(bestAnime.title, binding.animeTitle)) {
            return emptyList<DanmakuEpisodeResult>() to true
        }
        val freshEps = runCatching { getEpisodes(bestAnime.animeId, boundSrc) }.getOrDefault(emptyList())
        if (freshEps.isNotEmpty()) {
            updateBindingResolvedIds(vodTitle, bestAnime.animeId)
        }
        return freshEps to true
    }

    suspend fun autoFetchDanmaku(
        vodTitle: String,
        episodeName: String,
        episodeIndex: Int
    ): Pair<String, List<DanmakuComment>> {
        // 1. 优先复用该影片已记住的手动选定弹幕剧集（跨集、重启后自动按集数顺延匹配）
        val binding = getSeriesDanmakuBinding(vodTitle)
        if (binding != null) {
            val boundSrc = binding.sourceId.ifBlank { null }
            val boundRes = runCatching {
                val vodEpNum = extractEpisodeNumber(episodeName) ?: (episodeIndex + 1)
                val targetEpNum = (vodEpNum + binding.epDelta).coerceAtLeast(1)
                val (eps, wasRefreshed) = resolveEpisodesForBinding(vodTitle, binding, boundSrc)
                if (eps.isNotEmpty()) {
                    val extraRegex = Regex("(预告|花絮|特辑|先导|彩蛋|番外|\\bpv\\b|\\bsp\\b)", RegexOption.IGNORE_CASE)
                    val wantExtra = extraRegex.containsMatchIn(episodeName)
                    val regularEps = if (wantExtra) eps else eps.filter { epItem ->
                        !extraRegex.containsMatchIn(epItem.episodeTitle)
                    }.ifEmpty { eps }
                    val exactSameEpCandidate = if (
                        !wasRefreshed &&
                        binding.lastPickedEpisodeId.isNotBlank() &&
                        binding.lastVodEpisodeIndex >= 0 &&
                        episodeIndex == binding.lastVodEpisodeIndex
                    ) {
                        eps.firstOrNull { it.episodeId == binding.lastPickedEpisodeId }
                    } else null
                    val idxCandidate = if (binding.hasIndexDelta && episodeIndex >= 0) {
                        eps.getOrNull(episodeIndex + binding.indexDelta)
                    } else null
                    val anchoredCandidate = if (
                        !wasRefreshed &&
                        binding.lastPickedEpisodeId.isNotBlank() &&
                        binding.lastVodEpisodeIndex >= 0 &&
                        episodeIndex >= 0 &&
                        episodeIndex != binding.lastVodEpisodeIndex
                    ) {
                        val step = episodeIndex - binding.lastVodEpisodeIndex
                        val regLastIdx = regularEps.indexOfFirst { it.episodeId == binding.lastPickedEpisodeId }
                        val regCand = if (regLastIdx >= 0) regularEps.getOrNull(regLastIdx + step) else null
                        if (regCand != null) regCand else {
                            val lastIdx = eps.indexOfFirst { it.episodeId == binding.lastPickedEpisodeId }
                            if (lastIdx >= 0) eps.getOrNull(lastIdx + step) else null
                        }
                    } else null
                    val suspectDelta = kotlin.math.abs(binding.epDelta) >= 20
                    val numMatched = if (!suspectDelta) {
                        regularEps.firstOrNull { it.episodeNumber == targetEpNum }
                            ?: regularEps.firstOrNull { extractEpisodeNumber(it.episodeTitle) == targetEpNum }
                    } else null
                    val rawMatched = exactSameEpCandidate
                        ?: numMatched
                        ?: anchoredCandidate
                        ?: idxCandidate
                        ?: regularEps.firstOrNull { it.episodeNumber == vodEpNum }
                        ?: regularEps.firstOrNull { extractEpisodeNumber(it.episodeTitle) == vodEpNum }
                        ?: if (!suspectDelta && targetEpNum in 1..regularEps.size) regularEps.getOrNull(targetEpNum - 1) else null
                        ?: if (vodEpNum in 1..regularEps.size) regularEps.getOrNull(vodEpNum - 1) else null
                    val targetEp = if (
                        rawMatched != null &&
                        !wasRefreshed &&
                        binding.lastPickedEpisodeId.isNotBlank() &&
                        binding.lastVodEpisodeIndex >= 0 &&
                        episodeIndex != binding.lastVodEpisodeIndex &&
                        rawMatched.episodeId == binding.lastPickedEpisodeId
                    ) {
                        anchoredCandidate ?: idxCandidate ?: rawMatched
                    } else {
                        rawMatched
                    }
                    if (targetEp != null && targetEp.episodeId.isNotBlank() && targetEp.episodeId != "0") {
                        val comments = fetchCommentsByEpisodeId(targetEp.episodeId, boundSrc)
                        if (comments.isNotEmpty()) {
                            if (wasRefreshed) {
                                updateBindingResolvedIds(vodTitle, "", targetEp.episodeId, episodeIndex)
                            }
                            "${binding.animeTitle} · ${targetEp.episodeTitle}" to comments
                        } else null
                    } else null
                } else null
            }.getOrNull()
            if (boundRes != null && boundRes.second.isNotEmpty()) return boundRes
        }
        val primary = runCatching { autoFetchDanmakuOnce(vodTitle, episodeName, episodeIndex, vodTitle) }.getOrNull()
        if (primary != null && primary.second.isNotEmpty()) return primary
        val stripped = vodTitle
            .replace(Regex("[（(\\[【].*?[）)\\]】]"), "")
            .trim()
        val fallbacks = buildList {
            val noSeason = stripSeasonTokens(stripped)
            if (noSeason.length >= 2 && noSeason != stripped) add(noSeason)
            val colonPrefix = stripped.split(Regex("[：:·]|\\s+-\\s+"), limit = 2).firstOrNull()?.trim().orEmpty()
            if (colonPrefix.length >= 2 && colonPrefix != stripped && !contains(colonPrefix)) add(colonPrefix)
            val spacePrefix = stripped.split(Regex("\\s+"), limit = 2).firstOrNull()?.trim().orEmpty()
            if (spacePrefix.length >= 2 && spacePrefix != stripped && !contains(spacePrefix)) add(spacePrefix)
        }
        for (fb in fallbacks) {
            val res = runCatching { autoFetchDanmakuOnce(fb, episodeName, episodeIndex, vodTitle) }.getOrNull()
            if (res != null && res.second.isNotEmpty()) return res
        }
        return primary ?: ("" to emptyList())
    }

    private suspend fun autoFetchDanmakuOnce(
        queryTitle: String,
        episodeName: String,
        episodeIndex: Int,
        originalVodTitle: String = queryTitle
    ): Pair<String, List<DanmakuComment>> = coroutineScope {
        val (baseUrl, isHidden) = resolveActiveBaseUrl()
        val cleanOriginal = originalVodTitle
            .replace(Regex("[（(\\[【].*?[）)\\]】]"), "")
            .trim()
            .ifBlank { originalVodTitle.trim() }
        val cleanQuery = queryTitle
            .replace(Regex("[（(\\[【].*?[）)\\]】]"), "")
            .trim()
            .ifBlank { queryTitle.trim() }
        val targetSeason = extractSeasonNumber(cleanOriginal)
        val baseSeriesTitle = stripSeasonTokens(cleanOriginal).ifBlank { cleanQuery }
        val epNum = extractEpisodeNumber(episodeName) ?: (episodeIndex + 1)
        val sTag = "S${(targetSeason ?: 1).toString().padStart(2, '0')}"
        val fileName = if (epNum > 0) {
            "$baseSeriesTitle ${sTag}E${epNum.toString().padStart(2, '0')}"
        } else {
            cleanQuery
        }

        val candidates = LinkedHashMap<String, DanmakuCandidate>()
        fun putCandidate(cand: DanmakuCandidate) {
            val prev = candidates[cand.episodeId]
            if (prev == null || cand.matchScore > prev.matchScore) {
                candidates[cand.episodeId] = cand
            }
        }

        val matchDeferred = async {
            runCatching {
                val payload = JSONObject().apply { put("fileName", fileName) }.toString()
                httpPostJson(buildEndpoint(baseUrl, "/api/v2/match"), payload, isHidden)
            }.getOrNull()
        }
        val searchQueries = listOf(cleanQuery, baseSeriesTitle).filter { it.isNotBlank() }.distinct()
        val searchDeferreds = searchQueries.map { q ->
            async { runCatching { searchAnime(q) }.getOrDefault(emptyList()) }
        }

        val matchResp = matchDeferred.await()
        if (!matchResp.isNullOrBlank()) {
            val matchObj = runCatching { JSONObject(matchResp) }.getOrNull()
            val matches = matchObj?.optJSONArray("matches")
            if (matches != null) {
                val count = minOf(matches.length(), 8)
                for (i in 0 until count) {
                    val m = matches.optJSONObject(i) ?: continue
                    val epId = m.opt("episodeId")?.toString().orEmpty()
                    if (epId.isNotBlank() && epId != "0" && epId != "null") {
                        val aTitle = m.optString("animeTitle").orEmpty()
                        val eTitle = m.optString("episodeTitle").orEmpty()
                        val mEp = extractEpisodeNumber(eTitle)
                        if (mEp != null && mEp != epNum) continue
                        val epScore = when {
                            mEp != null && mEp == epNum -> 1500
                            epNum == 1 -> 100
                            else -> -1200
                        }
                        val score = scoreTitleAndSeason(cleanOriginal, targetSeason, aTitle) + epScore
                        val label = buildString {
                            append(aTitle)
                            if (eTitle.isNotBlank()) append(" · $eTitle")
                        }.ifBlank { fileName }
                        putCandidate(DanmakuCandidate(epId, label, score))
                    }
                }
            }
        }

        val mergedAnimes = searchDeferreds.awaitAll().flatten().distinctBy { it.animeId }
            .sortedByDescending { scoreTitleAndSeason(cleanOriginal, targetSeason, it.title) }
            .take(8)

        if (mergedAnimes.isNotEmpty()) {
            val animeEps = mergedAnimes.map { anime ->
                async {
                    val titleScore = scoreTitleAndSeason(cleanOriginal, targetSeason, anime.title)
                    if (titleScore < -1000) return@async null
                    val eps = runCatching { getEpisodes(anime.animeId) }.getOrDefault(emptyList())
                    if (eps.isEmpty()) return@async null
                    val wantExtra = listOf("预告", "花絮", "特辑", "先导", "彩蛋", "pv", "sp", "番外")
                        .any { episodeName.lowercase(Locale.ROOT).contains(it) }
                    val regularEps = if (wantExtra) eps else eps.filter { epItem ->
                        val low = epItem.episodeTitle.lowercase(Locale.ROOT)
                        listOf("预告", "花絮", "特辑", "先导", "彩蛋", "pv", "sp").none { low.contains(it) }
                    }.ifEmpty { eps }
                    val exactEp = regularEps.firstOrNull { it.episodeNumber == epNum }
                        ?: regularEps.firstOrNull { extractEpisodeNumber(it.episodeTitle) == epNum }
                    val idxEp = if (exactEp == null && epNum in 1..regularEps.size) regularEps.getOrNull(epNum - 1) else null
                    val targetEp = exactEp ?: idxEp ?: return@async null
                    if (targetEp.episodeId.isBlank() || targetEp.episodeId == "0") return@async null
                    val epScore = if (exactEp != null) 1500 else 700
                    DanmakuCandidate(
                        episodeId = targetEp.episodeId,
                        label = "${anime.title} · ${targetEp.episodeTitle}",
                        matchScore = titleScore + epScore
                    )
                }
            }.awaitAll()
            for (c in animeEps) {
                if (c != null) putCandidate(c)
            }
        }

        if (candidates.isEmpty()) return@coroutineScope "" to emptyList()

        val topCandidates = candidates.values
            .filter { it.matchScore > -1500 }
            .ifEmpty { candidates.values.toList() }
            .sortedByDescending { it.matchScore }
            .take(8)

        val fetched = topCandidates.map { cand ->
            async {
                val comments = runCatching { fetchCommentsByEpisodeId(cand.episodeId) }.getOrNull()
                if (!comments.isNullOrEmpty()) cand to comments else null
            }
        }.awaitAll().filterNotNull()

        val best = fetched.maxByOrNull { (cand, comments) ->
            cand.matchScore + (comments.size.coerceAtMost(5000) / 15)
        }
        best?.let { (cand, comments) -> cand.label to comments } ?: ("" to emptyList())
    }

    suspend fun searchAnime(keyword: String, sourceIdOverride: String? = null): List<DanmakuAnimeResult> {
        val q = keyword.trim()
        if (q.isEmpty()) return emptyList()
        val (baseUrl, isHidden) = resolveBaseUrlForSource(sourceIdOverride)
        val encoded = URLEncoder.encode(q, "UTF-8")
        val raw = httpGet(buildEndpoint(baseUrl, "/api/v2/search/anime?keyword=$encoded"), isHidden)
        val obj = JSONObject(raw)
        val arr = obj.optJSONArray("animes") ?: return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                val item = arr.optJSONObject(i) ?: continue
                val id = item.opt("animeId")?.toString().orEmpty()
                val title = item.optString("animeTitle")
                if (id.isNotBlank() && title.isNotBlank()) {
                    add(
                        DanmakuAnimeResult(
                            animeId = id,
                            title = title,
                            typeDesc = item.optString("typeDescription"),
                            episodeCount = item.optInt("episodeCount", 0)
                        )
                    )
                }
            }
        }
    }

    private suspend fun getBangumiWithTitle(
        animeId: String,
        sourceIdOverride: String? = null
    ): Pair<String, List<DanmakuEpisodeResult>> {
        val (baseUrl, isHidden) = resolveBaseUrlForSource(sourceIdOverride)
        val raw = httpGet(buildEndpoint(baseUrl, "/api/v2/bangumi/${URLEncoder.encode(animeId, "UTF-8")}"), isHidden)
        val obj = JSONObject(raw)
        val bangumi = obj.optJSONObject("bangumi") ?: obj
        val title = bangumi.optString("animeTitle").trim()
        val arr = bangumi.optJSONArray("episodes") ?: return title to emptyList()
        val eps = buildList {
            for (i in 0 until arr.length()) {
                val item = arr.optJSONObject(i) ?: continue
                val epId = item.opt("episodeId")?.toString().orEmpty()
                val epTitle = item.optString("episodeTitle").ifBlank { "第${i + 1}集" }
                val rawEpNum = item.opt("episodeNumber")?.toString()?.trim().orEmpty()
                val parsedRawEp = rawEpNum.toIntOrNull() ?: rawEpNum.toFloatOrNull()?.toInt()
                val epNum = parsedRawEp?.takeIf { it > 0 }
                    ?: extractEpisodeNumber(epTitle)
                    ?: (i + 1)
                if (epId.isNotBlank()) {
                    add(DanmakuEpisodeResult(episodeId = epId, episodeTitle = epTitle, episodeNumber = epNum))
                }
            }
        }
        return title to eps
    }

    suspend fun getEpisodes(animeId: String, sourceIdOverride: String? = null): List<DanmakuEpisodeResult> {
        return getBangumiWithTitle(animeId, sourceIdOverride).second
    }

    suspend fun fetchCommentsByEpisodeId(episodeId: String, sourceIdOverride: String? = null): List<DanmakuComment> {
        val (baseUrl, isHidden) = resolveBaseUrlForSource(sourceIdOverride)
        val raw = httpGet(
            buildEndpoint(baseUrl, "/api/v2/comment/${URLEncoder.encode(episodeId, "UTF-8")}?format=json"),
            isHidden
        )
        val obj = JSONObject(raw)
        val arr = obj.optJSONArray("comments") ?: return emptyList()
        val result = ArrayList<DanmakuComment>(arr.length())
        for (i in 0 until arr.length()) {
            val item = arr.optJSONObject(i) ?: continue
            val text = item.optString("m").trim()
            if (text.isEmpty()) continue
            val pParts = item.optString("p").split(',')
            val timeSec = pParts.getOrNull(0)?.toFloatOrNull() ?: continue
            val mode = pParts.getOrNull(1)?.toIntOrNull() ?: 1
            val colorInt = pParts.getOrNull(2)?.toIntOrNull() ?: 16777215
            result.add(
                DanmakuComment(
                    timeSec = timeSec,
                    mode = mode,
                    colorInt = colorInt,
                    text = text
                )
            )
        }
        result.sortBy { it.timeSec }
        return result
    }


    private fun localDanmakuFile(key: String): File {
        val dir = File(appContext.filesDir, "tvbox_danmaku_cache")
        if (!dir.exists()) dir.mkdirs()
        val md = MessageDigest.getInstance("SHA-256").digest(key.toByteArray(Charsets.UTF_8))
        val hex = md.joinToString("") { "%02x".format(it) }.take(32)
        return File(dir, "$hex.json")
    }

    private fun candidateKeys(key: String): List<String> {
        val trimmed = key.trim()
        if (trimmed.isEmpty()) return emptyList()
        val base = trimmed.substringBeforeLast('.', trimmed)
        return listOf(trimmed, "$base.mp4", "$base.ts", "$base.mkv", base).filter { it.isNotBlank() }.distinct()
    }

    fun hasLocalDanmaku(key: String): Boolean {
        return candidateKeys(key).any { cand ->
            val f = localDanmakuFile(cand)
            f.exists() && f.length() > 2L
        }
    }

    fun saveLocalDanmaku(key: String, comments: List<DanmakuComment>) {
        if (comments.isEmpty()) return
        runCatching {
            val arr = JSONArray()
            for (c in comments) {
                arr.put(JSONObject().apply {
                    put("t", c.timeSec.toDouble())
                    put("m", c.mode)
                    put("c", c.colorInt)
                    put("s", c.text)
                })
            }
            localDanmakuFile(key).writeText(arr.toString(), Charsets.UTF_8)
        }
    }

    fun loadLocalDanmaku(key: String): List<DanmakuComment> {
        return runCatching {
            val f = candidateKeys(key)
                .map { localDanmakuFile(it) }
                .firstOrNull { it.exists() && it.length() > 2L }
                ?: return emptyList()
            val arr = JSONArray(f.readText(Charsets.UTF_8))
            val out = ArrayList<DanmakuComment>(arr.length())
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val text = o.optString("s")
                if (text.isEmpty()) continue
                out.add(
                    DanmakuComment(
                        timeSec = o.optDouble("t", 0.0).toFloat(),
                        mode = o.optInt("m", 1),
                        colorInt = o.optInt("c", 16777215),
                        text = text
                    )
                )
            }
            out.sortBy { it.timeSec }
            out
        }.getOrDefault(emptyList())
    }

    fun deleteLocalDanmaku(key: String) {
        candidateKeys(key).forEach { cand ->
            runCatching { localDanmakuFile(cand).delete() }
        }
    }

    private fun extractEpisodeNumber(name: String): Int? {
        val withoutExt = name.trim()
            .replace(Regex("(?i)\\.(?:mp4|mkv|avi|ts|m2ts|mov|flv|wmv|webm|rmvb|iso|mpg|mpeg|m4v)$"), "")
            .trim()
        if (withoutExt.isEmpty()) return null
        // 优先匹配明确的 S01E20 / S01.E20 / S01_E20v2 格式，避免被片名或年份干扰
        Regex("(?i)(?:^|[^a-z0-9])s\\d{1,2}[\\s._-]*e(\\d{1,4})(?:v\\d+)?(?=$|[^0-9])").find(withoutExt)?.let { m ->
            m.groupValues[1].toIntOrNull()?.takeIf { it > 0 }?.let { return it }
        }
        val cleaned = withoutExt
            .replace(Regex("(?i)(?:2160p|1080p|720p|480p|360p|8k|4k|2k|h\\.?265|h\\.?264|x265|x264|hevc|avc|av1|vp9|hdr10\\+?|hdr|dolby|dovi|dv|120fps|60fps|30fps|24fps|10bit|8bit|aac|ddp|dd\\+|dd|ac3|eac3|flac|dts|atmos|truehd|opus|mp3|pcm|web-?dl|webrip|bluray|bdrip|remux|hdrip|dvdrip|hdtv)"), " ")
            .replace(Regex("(?i)\\b[257]\\.[01]\\b"), " ")
            .replace(Regex("\\b\\d{4}[-/.]\\d{1,2}[-/.]\\d{1,2}\\b"), " ")
            .replace(Regex("\\b\\d{8}\\b"), " ")
            .replace(Regex("(?<!\\d)(?:19|20)\\d{2}(?!\\d)"), " ")
            .replace(Regex("第\\s*[一二两三四五六七八九十0-9]+\\s*[季部辑]"), " ")
            .replace(Regex("(?i)season\\s*\\d{1,2}"), " ")
            .replace(Regex("(?i)(?:^|[^a-z0-9])s\\d{1,2}(?=e|[^a-z0-9]|$)"), " ")
        Regex("第\\s*(\\d{1,4})\\s*[集话話回期]").find(cleaned)?.let { m ->
            m.groupValues[1].toIntOrNull()?.takeIf { it > 0 }?.let { return it }
        }
        Regex("(?<!\\d)(\\d{1,4})\\s*[集话話回期]").find(cleaned)?.let { m ->
            m.groupValues[1].toIntOrNull()?.takeIf { it > 0 }?.let { return it }
        }
        Regex("(?i)(?:^|[^a-z])(?:episode|ep|e)[\\s._-]*(\\d{1,4})(?:v\\d+)?(?=$|[^0-9])").find(cleaned)?.let { m ->
            m.groupValues[1].toIntOrNull()?.takeIf { it > 0 }?.let { return it }
        }
        Regex("第\\s*([一二两三四五六七八九十]+)\\s*[集话話回期]").find(cleaned)?.let { m ->
            parseCnOrArabicInt(m.groupValues[1])?.takeIf { it > 0 }?.let { return it }
        }
        val nums = Regex("(?<!\\d)(\\d{1,4})(?!\\d)").findAll(cleaned)
            .mapNotNull { it.groupValues[1].toIntOrNull() }
            .filter { it > 0 }
            .toList()
        return nums.lastOrNull()
    }
}
