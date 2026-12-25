package com.jaben.jtv.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.security.MessageDigest
import java.nio.charset.Charset
import java.util.Locale
import java.util.zip.ZipInputStream

data class SubtitleCue(
    val startMs: Long,
    val endMs: Long,
    val text: String
)

data class SubtitleSearchItem(
    val id: String,
    val title: String,
    val lang: String, // "zh" | "en" | "bilingual" | "other"
    val format: String, // "srt" | "ass" | "vtt" | "ssa" | ""
    val url: String,
    val source: String, // "迅雷" | "伪射手"
    val score: Int = 0,
    val assrtDetailId: String = "",
    val durationMs: Long = 0L
) {
    val langLabel: String
        get() = when (lang) {
            "bilingual" -> "中英"
            "zh" -> "中文"
            "en" -> "英文"
            else -> "其他"
        }

    val durationLabel: String
        get() {
            if (durationMs <= 0L) return ""
            val totalSec = durationMs / 1000L
            val h = totalSec / 3600L
            val m = (totalSec % 3600L) / 60L
            val s = totalSec % 60L
            return if (h > 0L) String.format(Locale.ROOT, "%d:%02d:%02d", h, m, s)
            else String.format(Locale.ROOT, "%02d:%02d", m, s)
        }
}

data class SubtitleSettings(
    val enabled: Boolean = true,
    val preferredLang: String = "bilingual", // "zh" | "en" | "bilingual"
    val fontSizeSp: Float = 22f,
    val bottomMarginPct: Float = 8f, // 2f..35f
    val offsetSec: Float = 0f, // 无上下限
    val bgOpacity: Float = 0.55f, // 0f..0.9f
    val textColorHex: String = "#FFFFFF",
    val outlineEnabled: Boolean = true,
    val assrtToken: String = ""
)

data class RememberedSubtitle(
    val displayName: String,
    val offsetSec: Float,
    val cues: List<SubtitleCue>
)

class TvBoxSubtitleManager(private val context: Context) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    companion object {
        private const val PREFS_NAME = "jtv_subtitle_prefs"
        private const val KEY_ENABLED = "enabled"
        private const val KEY_LANG = "preferred_lang"
        private const val KEY_FONT_SIZE = "font_size_sp"
        private const val KEY_BOTTOM_MARGIN = "bottom_margin_pct"
        private const val KEY_OFFSET_SEC = "offset_sec"
        private const val KEY_BG_OPACITY = "bg_opacity"
        private const val KEY_TEXT_COLOR = "text_color_hex"
        private const val KEY_OUTLINE = "outline_enabled"
        private const val KEY_ASSRT_TOKEN = "assrt_token"
        private const val KEY_SERIES_OFFSET_PREFIX = "series_offset_"

        private val SRT_TIME_RE = Regex(
            """(\d{1,2}):(\d{2}):(\d{2})[,.](\d{1,3})\s*-->\s*(\d{1,2}):(\d{2}):(\d{2})[,.](\d{1,3})"""
        )
        private val VTT_SHORT_TIME_RE = Regex(
            """(\d{1,2}):(\d{2})\.(\d{1,3})\s*-->\s*(\d{1,2}):(\d{2})\.(\d{1,3})"""
        )
        private val HTML_TAG_RE = Regex("""<[^>]+>""")
        private val ASS_TAG_RE = Regex("""\{[^}]*\}""")
        private val CLEAN_TITLE_EXT_RE = Regex("""\.(mp4|mkv|avi|mov|wmv|flv|webm|ts|m2ts|m3u8|rmvb|mpg|mpeg)$""", RegexOption.IGNORE_CASE)
        private val CLEAN_NOISE_RE = Regex(
            """\b(2160p|1080p|720p|480p|4k|8k|hdr10?|dv|dolby|vision|remux|bluray|blu-ray|bdrip|webrip|web-dl|webdl|hdtv|x264|x265|h264|h265|hevc|avc|aac|ac3|eac3|dts|atmos|truehd|ddp\d?\.?\d?|10bit|8bit|nf|amzn|dsnp|max|hbo|atvp)\b""",
            RegexOption.IGNORE_CASE
        )

        fun cleanSearchKeyword(raw: String): String {
            var s = raw.trim()
            s = CLEAN_TITLE_EXT_RE.replace(s, "")
            s = s.replace('.', ' ').replace('_', ' ')
            s = CLEAN_NOISE_RE.replace(s, " ")
            s = s.replace(Regex("""\s+"""), " ").trim()
            return s.ifBlank { raw.trim() }
        }

        fun classifyLanguage(rawTitle: String, rawLangs: List<String> = emptyList()): String {
            val t = rawTitle.lowercase(Locale.ROOT)
            val l = rawLangs.joinToString(" ").lowercase(Locale.ROOT)
            val combined = "$t $l"

            val hasBilingualHint = combined.contains("中英") ||
                combined.contains("双语") ||
                combined.contains("简英") ||
                combined.contains("繁英") ||
                combined.contains("chs&eng") ||
                combined.contains("cht&eng") ||
                combined.contains("chi&eng") ||
                combined.contains("chs_eng") ||
                combined.contains("zh-en") ||
                combined.contains("zh&en") ||
                combined.contains("bilingual") ||
                combined.contains("dual") ||
                (combined.contains("简体") && combined.contains("英文")) ||
                (combined.contains("繁体") && combined.contains("英文")) ||
                (combined.contains("中文") && combined.contains("英文")) ||
                (rawLangs.any { it.contains("中") || it.contains("简") || it.contains("繁") || it.equals("zh", true) || it.equals("chi", true) } &&
                    rawLangs.any { it.contains("英") || it.equals("en", true) || it.equals("eng", true) })

            if (hasBilingualHint) return "bilingual"

            val hasZh = combined.contains("中字") ||
                combined.contains("中文") ||
                combined.contains("简体") ||
                combined.contains("繁体") ||
                combined.contains("简中") ||
                combined.contains("繁中") ||
                combined.contains("chs") ||
                combined.contains("cht") ||
                combined.contains("chi") ||
                combined.contains("zh-cn") ||
                combined.contains("zh-tw") ||
                combined.contains("zh-hk") ||
                combined.contains("sc") && (combined.contains(".sc.") || combined.contains("_sc_")) ||
                combined.contains("tc") && (combined.contains(".tc.") || combined.contains("_tc_"))

            val hasEn = combined.contains("英文") ||
                combined.contains("英语") ||
                combined.contains(".eng.") ||
                combined.contains("_eng_") ||
                combined.contains(" eng ") ||
                combined.contains(".en.") ||
                combined.contains("english") ||
                rawLangs.any { it.contains("英") || it.equals("en", true) || it.equals("eng", true) }

            return when {
                hasZh && hasEn -> "bilingual"
                hasZh -> "zh"
                hasEn -> "en"
                else -> "other"
            }
        }

        fun normalizeApiDurationMs(raw: Long): Long {
            if (raw <= 0L) return 0L
            // 迅雷接口常见返回毫秒（如 2580000）或秒（如 2580）
            return when {
                raw >= 100_000L -> raw
                raw in 30L..40_000L -> raw * 1000L
                else -> 0L
            }
        }

        /**
         * 根据字幕来源视频时长与当前影片总时长计算建议时间偏移（秒）。
         * 仅在两者都有效且差值在 2s..90s（常见片头/前情差异）时自动校准；
         * 差值超过 90s（不同剪辑版本）返回 null，避免误偏移几分钟。
         */
        fun computeAutoOffsetSec(videoDurationMs: Long, subtitleDurationMs: Long): Float? {
            if (videoDurationMs <= 0L || subtitleDurationMs <= 0L) return null
            val diffMs = videoDurationMs - subtitleDurationMs
            val absDiff = kotlin.math.abs(diffMs)
            if (absDiff < 2_000L) return 0f
            if (absDiff > 90_000L) return null
            // 四舍五入到 0.5s 粒度
            val sec = diffMs / 1000.0
            return (kotlin.math.round(sec * 2.0) / 2.0).toFloat()
        }

        fun formatDurationCompact(ms: Long): String {
            if (ms <= 0L) return ""
            val totalSec = ms / 1000L
            val h = totalSec / 3600L
            val m = (totalSec % 3600L) / 60L
            val s = totalSec % 60L
            return if (h > 0L) String.format(Locale.ROOT, "%d:%02d:%02d", h, m, s)
            else String.format(Locale.ROOT, "%02d:%02d", m, s)
        }

        fun activeCueText(cues: List<SubtitleCue>, positionMs: Long, offsetSec: Float): String {
            if (cues.isEmpty()) return ""
            val targetMs = positionMs - (offsetSec * 1000f).toLong()
            var lo = 0
            var hi = cues.lastIndex
            var candidate = -1
            while (lo <= hi) {
                val mid = (lo + hi) ushr 1
                if (cues[mid].startMs <= targetMs) {
                    candidate = mid
                    lo = mid + 1
                } else {
                    hi = mid - 1
                }
            }
            if (candidate < 0) return ""
            val sb = StringBuilder()
            // 向前最多回看 4 条以兼容重叠的双语 ASS Dialogue
            val startCheck = (candidate - 4).coerceAtLeast(0)
            for (i in startCheck..candidate) {
                val c = cues[i]
                if (targetMs in c.startMs..c.endMs && c.text.isNotBlank()) {
                    if (sb.isNotEmpty()) sb.append('\n')
                    sb.append(c.text)
                }
            }
            return sb.toString()
        }
    }

    fun getSettings(): SubtitleSettings {
        val lang = prefs.getString(KEY_LANG, "bilingual")
            ?.takeIf { it == "zh" || it == "en" || it == "bilingual" }
            ?: "bilingual"
        return SubtitleSettings(
            enabled = prefs.getBoolean(KEY_ENABLED, true),
            preferredLang = lang,
            fontSizeSp = prefs.getFloat(KEY_FONT_SIZE, 22f).coerceIn(14f, 42f),
            bottomMarginPct = prefs.getFloat(KEY_BOTTOM_MARGIN, 8f).coerceIn(2f, 35f),
            offsetSec = prefs.getFloat(KEY_OFFSET_SEC, 0f).let { if (it.isFinite()) it else 0f },
            bgOpacity = prefs.getFloat(KEY_BG_OPACITY, 0.55f).coerceIn(0f, 0.9f),
            textColorHex = prefs.getString(KEY_TEXT_COLOR, "#FFFFFF").orEmpty().ifBlank { "#FFFFFF" },
            outlineEnabled = prefs.getBoolean(KEY_OUTLINE, true),
            assrtToken = prefs.getString(KEY_ASSRT_TOKEN, "").orEmpty().trim()
        )
    }

    fun saveSettings(s: SubtitleSettings) {
        prefs.edit()
            .putBoolean(KEY_ENABLED, s.enabled)
            .putString(KEY_LANG, s.preferredLang)
            .putFloat(KEY_FONT_SIZE, s.fontSizeSp.coerceIn(14f, 42f))
            .putFloat(KEY_BOTTOM_MARGIN, s.bottomMarginPct.coerceIn(2f, 35f))
            .putFloat(KEY_OFFSET_SEC, s.offsetSec.let { if (it.isFinite()) it else 0f })
            .putFloat(KEY_BG_OPACITY, s.bgOpacity.coerceIn(0f, 0.9f))
            .putString(KEY_TEXT_COLOR, s.textColorHex.ifBlank { "#FFFFFF" })
            .putBoolean(KEY_OUTLINE, s.outlineEnabled)
            .putString(KEY_ASSRT_TOKEN, s.assrtToken.trim())
            .apply()
    }

    fun getSeriesOffsetSec(seriesTitle: String): Float {
        val key = seriesTitle.trim()
        if (key.isEmpty()) return 0f
        return prefs.getFloat("$KEY_SERIES_OFFSET_PREFIX$key", 0f).let { if (it.isFinite()) it else 0f }
    }

    fun saveSeriesOffsetSec(seriesTitle: String, offsetSec: Float) {
        val key = seriesTitle.trim()
        if (key.isEmpty()) return
        prefs.edit().putFloat("$KEY_SERIES_OFFSET_PREFIX$key", offsetSec.let { if (it.isFinite()) it else 0f }).apply()
    }

    private fun httpGetBytes(urlStr: String, timeoutMs: Int = 10_000): ByteArray {
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            instanceFollowRedirects = true
            connectTimeout = timeoutMs
            readTimeout = timeoutMs + 4_000
            setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/126.0.0.0 Safari/537.36")
            setRequestProperty("Accept", "*/*")
        }
        return try {
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else (conn.errorStream ?: conn.inputStream)
            stream.use { it.readBytes() }
        } finally {
            conn.disconnect()
        }
    }

    private fun searchXunlei(query: String): List<SubtitleSearchItem> {
        return runCatching {
            val enc = URLEncoder.encode(query, "UTF-8")
            val url = "https://api-shoulei-ssl.xunlei.com/oracle/subtitle?name=$enc"
            val txt = httpGetBytes(url, 8_000).toString(Charsets.UTF_8)
            val root = JSONObject(txt)
            if (root.optInt("code", -1) != 0) return@runCatching emptyList()
            val arr = root.optJSONArray("data") ?: return@runCatching emptyList()
            val out = ArrayList<SubtitleSearchItem>(arr.length())
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val subUrl = o.optString("url").trim()
                if (subUrl.isBlank()) continue
                val name = o.optString("name").trim().ifBlank { query }
                val ext = o.optString("ext").trim().lowercase(Locale.ROOT)
                    .ifBlank { subUrl.substringBefore('?').substringAfterLast('.', "").lowercase(Locale.ROOT) }
                val langsArr: JSONArray? = o.optJSONArray("languages")
                val langs = buildList {
                    if (langsArr != null) {
                        for (j in 0 until langsArr.length()) {
                            val lv = langsArr.optString(j).trim()
                            if (lv.isNotBlank()) add(lv)
                        }
                    }
                }
                val lang = classifyLanguage(name, langs)
                val cid = o.optString("cid").ifBlank { o.optString("gcid") }.ifBlank { i.toString() }
                val rawDur = o.optLong("duration", 0L)
                val durMs = normalizeApiDurationMs(rawDur)
                out.add(
                    SubtitleSearchItem(
                        id = "xl_$cid",
                        title = name,
                        lang = lang,
                        format = ext,
                        url = subUrl,
                        source = "迅雷",
                        score = o.optInt("score", 0),
                        durationMs = durMs
                    )
                )
            }
            out
        }.getOrDefault(emptyList())
    }

    private fun searchAssrt(query: String, token: String): List<SubtitleSearchItem> {
        if (token.isBlank()) return emptyList()
        return runCatching {
            val encTok = URLEncoder.encode(token, "UTF-8")
            val encQ = URLEncoder.encode(query, "UTF-8")
            val url = "https://api.assrt.net/v1/sub/search?token=$encTok&q=$encQ&cnt=20"
            val txt = httpGetBytes(url, 8_000).toString(Charsets.UTF_8)
            val root = JSONObject(txt)
            if (root.optInt("status", -1) != 0) return@runCatching emptyList()
            val subs = root.optJSONObject("sub")?.optJSONArray("subs") ?: return@runCatching emptyList()
            val out = ArrayList<SubtitleSearchItem>(subs.length())
            for (i in 0 until subs.length()) {
                val o = subs.optJSONObject(i) ?: continue
                val id = o.optString("id").trim()
                if (id.isBlank()) continue
                val name = o.optString("native_name").ifBlank { o.optString("videoname") }.trim()
                if (name.isBlank()) continue
                val langDesc = o.optJSONObject("lang")?.optString("desc").orEmpty()
                val lang = classifyLanguage("$name $langDesc", if (langDesc.isNotBlank()) listOf(langDesc) else emptyList())
                val subtype = o.optString("subtype").trim().lowercase(Locale.ROOT)
                out.add(
                    SubtitleSearchItem(
                        id = "assrt_$id",
                        title = name,
                        lang = lang,
                        format = subtype,
                        url = "",
                        source = "伪射手",
                        score = o.optInt("vote_score", 0),
                        assrtDetailId = id
                    )
                )
            }
            out
        }.getOrDefault(emptyList())
    }

    suspend fun searchSubtitles(
        rawQuery: String,
        langFilter: String,
        videoDurationMs: Long = 0L
    ): List<SubtitleSearchItem> = withContext(Dispatchers.IO) {
        val cleaned = cleanSearchKeyword(rawQuery)
        if (cleaned.isBlank()) return@withContext emptyList()
        val token = getSettings().assrtToken

        val combined = coroutineScope {
            val xlDeferred = async { searchXunlei(cleaned) }
            val assrtDeferred = async { searchAssrt(cleaned, token) }
            val list = ArrayList<SubtitleSearchItem>()
            list.addAll(xlDeferred.await())
            list.addAll(assrtDeferred.await())
            list
        }

        val dedup = combined.distinctBy { "${it.source}:${it.title}:${it.format}" }
        val filtered = when (langFilter) {
            "bilingual" -> dedup.filter { it.lang == "bilingual" }.ifEmpty { dedup }
            "zh" -> dedup.filter { it.lang == "zh" || it.lang == "bilingual" }.ifEmpty { dedup }
            "en" -> dedup.filter { it.lang == "en" || it.lang == "bilingual" }.ifEmpty { dedup }
            else -> dedup
        }

        filtered.sortedWith(
            compareByDescending<SubtitleSearchItem> {
                when {
                    it.lang == langFilter -> 3
                    langFilter != "bilingual" && it.lang == "bilingual" -> 2
                    it.lang != "other" -> 1
                    else -> 0
                }
            }.thenByDescending { item ->
                if (videoDurationMs <= 0L || item.durationMs <= 0L) 0
                else {
                    val diff = kotlin.math.abs(item.durationMs - videoDurationMs)
                    when {
                        diff <= 5_000L -> 4
                        diff <= 15_000L -> 3
                        diff <= 45_000L -> 2
                        diff <= 120_000L -> 1
                        else -> 0
                    }
                }
            }.thenBy { item ->
                if (videoDurationMs > 0L && item.durationMs > 0L) {
                    kotlin.math.abs(item.durationMs - videoDurationMs)
                } else {
                    Long.MAX_VALUE
                }
            }.thenByDescending {
                when (it.format) {
                    "ass", "ssa" -> 2
                    "srt", "vtt" -> 1
                    else -> 0
                }
            }.thenByDescending { it.score }
        )
    }

    private fun resolveAssrtDownloadUrl(detailId: String, token: String): String {
        if (detailId.isBlank() || token.isBlank()) return ""
        return runCatching {
            val encTok = URLEncoder.encode(token, "UTF-8")
            val encId = URLEncoder.encode(detailId, "UTF-8")
            val url = "https://api.assrt.net/v1/sub/detail?token=$encTok&id=$encId"
            val txt = httpGetBytes(url, 8_000).toString(Charsets.UTF_8)
            val root = JSONObject(txt)
            val subs = root.optJSONObject("sub")?.optJSONArray("subs") ?: return@runCatching ""
            if (subs.length() == 0) return@runCatching ""
            val s0 = subs.optJSONObject(0) ?: return@runCatching ""
            val fileList = s0.optJSONArray("filelist")
            if (fileList != null && fileList.length() > 0) {
                for (i in 0 until fileList.length()) {
                    val f = fileList.optJSONObject(i) ?: continue
                    val u = f.optString("url").trim()
                    val fn = f.optString("f").lowercase(Locale.ROOT)
                    if (u.isNotBlank() && (fn.endsWith(".srt") || fn.endsWith(".ass") || fn.endsWith(".vtt") || fn.endsWith(".ssa"))) {
                        return@runCatching u
                    }
                }
            }
            s0.optString("url").trim()
        }.getOrDefault("")
    }

    private fun decodeTextSmart(bytes: ByteArray): String {
        if (bytes.size >= 3 && bytes[0] == 0xEF.toByte() && bytes[1] == 0xBB.toByte() && bytes[2] == 0xBF.toByte()) {
            return String(bytes, 3, bytes.size - 3, Charsets.UTF_8)
        }
        if (bytes.size >= 2 && bytes[0] == 0xFF.toByte() && bytes[1] == 0xFE.toByte()) {
            return String(bytes, 2, bytes.size - 2, Charsets.UTF_16LE)
        }
        if (bytes.size >= 2 && bytes[0] == 0xFE.toByte() && bytes[1] == 0xFF.toByte()) {
            return String(bytes, 2, bytes.size - 2, Charsets.UTF_16BE)
        }
        val utf8 = String(bytes, Charsets.UTF_8)
        val replacementCount = utf8.count { it == '\uFFFD' }
        return if (replacementCount > 2) {
            runCatching { String(bytes, Charset.forName("GB18030")) }.getOrDefault(utf8)
        } else {
            utf8
        }
    }

    private fun extractSubFromZip(zipBytes: ByteArray): Pair<String, String>? {
        val candidates = mutableListOf<Pair<String, ByteArray>>()
        runCatching {
            ZipInputStream(ByteArrayInputStream(zipBytes)).use { zis ->
                while (true) {
                    val entry = zis.nextEntry ?: break
                    if (!entry.isDirectory) {
                        val lower = entry.name.lowercase(Locale.ROOT)
                        if (lower.endsWith(".srt") || lower.endsWith(".ass") || lower.endsWith(".vtt") || lower.endsWith(".ssa")) {
                            candidates.add(lower to zis.readBytes())
                        }
                    }
                    zis.closeEntry()
                }
            }
        }
        val best = candidates.maxByOrNull { (name, _) ->
            var s = 0
            if (name.contains("双语") || name.contains("中英") || name.contains("chs&eng")) s += 10
            if (name.endsWith(".ass") || name.endsWith(".ssa")) s += 3
            if (name.endsWith(".srt")) s += 2
            s
        } ?: return null
        return best.first to decodeTextSmart(best.second)
    }

    private fun toMs(h: Int, m: Int, s: Int, msStr: String): Long {
        val ms = when (msStr.length) {
            1 -> msStr.toLongOrNull()?.times(100L) ?: 0L
            2 -> msStr.toLongOrNull()?.times(10L) ?: 0L
            else -> msStr.take(3).toLongOrNull() ?: 0L
        }
        return ((h * 3600L) + (m * 60L) + s) * 1000L + ms
    }

    private fun parseAssTime(raw: String): Long? {
        val parts = raw.trim().split(":")
        if (parts.size != 3) return null
        val h = parts[0].toIntOrNull() ?: return null
        val m = parts[1].toIntOrNull() ?: return null
        val secParts = parts[2].split(".")
        val s = secParts[0].toIntOrNull() ?: return null
        val cs = secParts.getOrNull(1)?.take(2)?.toIntOrNull() ?: 0
        return ((h * 3600L) + (m * 60L) + s) * 1000L + cs * 10L
    }

    private fun cleanSubLine(raw: String): String {
        var s = raw.replace("\\N", "\n").replace("\\n", "\n").replace("\\h", " ")
        s = ASS_TAG_RE.replace(s, "")
        s = HTML_TAG_RE.replace(s, "")
        return s.lines().map { it.trim() }.filter { it.isNotEmpty() }.joinToString("\n")
    }

    private fun parseAss(text: String): List<SubtitleCue> {
        val cues = mutableListOf<SubtitleCue>()
        var inEvents = false
        var startIdx = 1
        var endIdx = 2
        var textIdx = 9
        for (rawLine in text.lineSequence()) {
            val line = rawLine.trim()
            if (line.startsWith("[Events]", ignoreCase = true)) {
                inEvents = true
                continue
            }
            if (line.startsWith("[") && inEvents) break
            if (!inEvents) continue
            if (line.startsWith("Format:", ignoreCase = true)) {
                val cols = line.substringAfter(':').split(",").map { it.trim().lowercase(Locale.ROOT) }
                cols.indexOf("start").takeIf { it >= 0 }?.let { startIdx = it }
                cols.indexOf("end").takeIf { it >= 0 }?.let { endIdx = it }
                cols.indexOf("text").takeIf { it >= 0 }?.let { textIdx = it }
                continue
            }
            if (!line.startsWith("Dialogue:", ignoreCase = true)) continue
            val payload = line.substringAfter(':').trimStart()
            val fields = payload.split(",", limit = textIdx + 1)
            if (fields.size <= textIdx) continue
            val st = parseAssTime(fields[startIdx]) ?: continue
            val et = parseAssTime(fields[endIdx]) ?: continue
            if (et <= st) continue
            val cleaned = cleanSubLine(fields[textIdx])
            if (cleaned.isNotBlank()) cues.add(SubtitleCue(st, et, cleaned))
        }
        return mergeSplitBilingualCues(cues)
    }

    /**
     * 合并双语字幕中被拆成多条重叠时间轴的中文续句：
     * 例如 1:04:02「English / 总共有三种球」+ 1:04:04「这叫做快浮」
     * 合并为同一条「English
总共有三种球 这叫做快浮」，同时出现、同时消失。
     */
    private fun mergeSplitBilingualCues(raw: List<SubtitleCue>): List<SubtitleCue> {
        if (raw.size <= 1) return raw
        val hasCjk = Regex("[\\u4e00-\\u9fff]")
        val hasLatin = Regex("[A-Za-z]{2,}")
        val sorted = raw.sortedBy { it.startMs }
        val out = ArrayList<SubtitleCue>(sorted.size)
        for (cue in sorted) {
            if (out.isEmpty()) {
                out.add(cue)
                continue
            }
            val prev = out.last()
            val overlaps = cue.startMs < prev.endMs && cue.endMs <= prev.endMs + 450L
            if (!overlaps) {
                out.add(cue)
                continue
            }
            val prevLines = prev.text.split('\n').map { it.trim() }.filter { it.isNotBlank() }
            val nextLines = cue.text.split('\n').map { it.trim() }.filter { it.isNotBlank() }
            val prevHasEn = prevLines.any { !hasCjk.containsMatchIn(it) && hasLatin.containsMatchIn(it) }
            val prevHasZh = prevLines.any { hasCjk.containsMatchIn(it) }
            val nextIsZhOnly = nextLines.isNotEmpty() && nextLines.all { hasCjk.containsMatchIn(it) }
            val prevIsEnOnly = prevLines.isNotEmpty() && prevLines.all { !hasCjk.containsMatchIn(it) && hasLatin.containsMatchIn(it) }

            if (prevHasEn && prevHasZh && nextIsZhOnly) {
                val enPart = prevLines.filter { !hasCjk.containsMatchIn(it) }.joinToString(" ").trim()
                val prevZh = prevLines.filter { hasCjk.containsMatchIn(it) }.joinToString(" ").trim()
                val nextZh = nextLines.joinToString(" ").trim()
                val mergedZh = if (prevZh.endsWith(nextZh) || prevZh.contains(nextZh)) prevZh else "$prevZh $nextZh".trim()
                val mergedText = if (enPart.isNotBlank()) "$enPart\n$mergedZh" else mergedZh
                out[out.lastIndex] = prev.copy(endMs = maxOf(prev.endMs, cue.endMs), text = mergedText)
            } else if (prevIsEnOnly && nextIsZhOnly) {
                val enPart = prevLines.joinToString(" ").trim()
                val zhPart = nextLines.joinToString(" ").trim()
                out[out.lastIndex] = prev.copy(endMs = maxOf(prev.endMs, cue.endMs), text = "$enPart\n$zhPart")
            } else {
                out.add(cue)
            }
        }
        return out
    }

    private fun parseSrtOrVtt(text: String): List<SubtitleCue> {
        val cues = mutableListOf<SubtitleCue>()
        val normalized = text.replace("\r\n", "\n").replace("\r", "\n")
        val blocks = normalized.split(Regex("""\n{2,}"""))
        for (block in blocks) {
            val lines = block.lines().map { it.trim() }.filter { it.isNotEmpty() }
            if (lines.size < 2) continue
            val timeLineIdx = lines.indexOfFirst { it.contains("-->") }
            if (timeLineIdx < 0) continue
            val tLine = lines[timeLineIdx]
            val m1 = SRT_TIME_RE.find(tLine)
            val pair: Pair<Long, Long>? = if (m1 != null) {
                val st = toMs(m1.groupValues[1].toInt(), m1.groupValues[2].toInt(), m1.groupValues[3].toInt(), m1.groupValues[4])
                val et = toMs(m1.groupValues[5].toInt(), m1.groupValues[6].toInt(), m1.groupValues[7].toInt(), m1.groupValues[8])
                st to et
            } else {
                val m2 = VTT_SHORT_TIME_RE.find(tLine)
                if (m2 != null) {
                    val st = toMs(0, m2.groupValues[1].toInt(), m2.groupValues[2].toInt(), m2.groupValues[3])
                    val et = toMs(0, m2.groupValues[4].toInt(), m2.groupValues[5].toInt(), m2.groupValues[6])
                    st to et
                } else null
            }
            if (pair == null || pair.second <= pair.first) continue
            val content = lines.drop(timeLineIdx + 1).joinToString("\n")
            val cleaned = cleanSubLine(content)
            if (cleaned.isNotBlank()) cues.add(SubtitleCue(pair.first, pair.second, cleaned))
        }
        return mergeSplitBilingualCues(cues)
    }

    suspend fun loadSubtitleCues(item: SubtitleSearchItem): Result<List<SubtitleCue>> = withContext(Dispatchers.IO) {
        runCatching {
            val token = getSettings().assrtToken
            val downloadUrl = if (item.url.isNotBlank()) {
                item.url
            } else if (item.assrtDetailId.isNotBlank()) {
                resolveAssrtDownloadUrl(item.assrtDetailId, token)
            } else ""
            require(downloadUrl.isNotBlank()) { "未获取到字幕下载地址" }

            val bytes = httpGetBytes(downloadUrl, 12_000)
            require(bytes.isNotEmpty()) { "字幕文件为空" }

            val isZip = bytes.size >= 2 && bytes[0] == 'P'.code.toByte() && bytes[1] == 'K'.code.toByte()
            val (nameHint, content) = if (isZip) {
                extractSubFromZip(bytes) ?: throw IllegalStateException("压缩包中未找到支持的字幕文件（srt/ass/vtt）")
            } else {
                item.format to decodeTextSmart(bytes)
            }

            val cues = if (nameHint.contains("ass") || nameHint.contains("ssa") || content.contains("[Events]")) {
                parseAss(content)
            } else {
                parseSrtOrVtt(content)
            }
            require(cues.isNotEmpty()) { "字幕解析结果为空，请换一条尝试" }
            cues
        }
    }

    private fun subtitleCacheFile(epKey: String): File {
        val dir = File(context.filesDir, "jtv_subtitles")
        if (!dir.exists()) dir.mkdirs()
        val digest = MessageDigest.getInstance("SHA-256").digest(epKey.trim().toByteArray(Charsets.UTF_8))
        val hex = buildString(digest.size * 2) {
            for (b in digest) append(String.format(Locale.ROOT, "%02x", b))
        }.take(24)
        return File(dir, "$hex.json")
    }

    /**
     * 生成跨站点通用的单集字幕记忆键（不包含 siteKey），
     * 自动换源或同一部剧在不同站点间切换时仍能准确命中已选字幕与时间偏移。
     */
    fun buildCrossSiteEpisodeKey(vodName: String, epName: String, epIndex: Int = -1): String {
        val cleanTitle = vodName.trim()
            .replace(Regex("[\\[【(（][^\\]】)）]*[\\]】)）]"), "")
            .replace(Regex("\\s+"), "")
            .lowercase(java.util.Locale.ROOT)
        val cleanEp = epName.trim()
            .replace(Regex("(?i)\\.(?:mp4|mkv|avi|ts|m2ts|mov|flv|wmv|webm|rmvb|iso|mpg|mpeg|m4v)$"), "")
            .trim()
        val sxe = Regex("(?i)(?:^|[^a-z0-9])s\\d{1,2}[\\s._-]*e(\\d{1,4})(?:v\\d+)?(?=$|[^0-9])").find(cleanEp)
        val explicit = Regex("(?:第\\s*(\\d{1,4})\\s*[集期话]|(?:^|[^a-z])(?:ep|e)[\\s._-]*(\\d{1,4})(?:v\\d+)?(?=$|[^0-9]))", RegexOption.IGNORE_CASE).find(cleanEp)
        val epNum = sxe?.groupValues?.get(1)?.toIntOrNull()
            ?: explicit?.groupValues?.drop(1)?.firstOrNull { it.isNotEmpty() }?.toIntOrNull()
            ?: Regex("\\d{1,4}").findAll(cleanEp).mapNotNull { it.value.toIntOrNull() }.toList().singleOrNull()
        val epPart = when {
            epNum != null -> "ep_$epNum"
            cleanEp.isNotBlank() -> cleanEp.lowercase(java.util.Locale.ROOT)
            epIndex >= 0 -> "idx_$epIndex"
            else -> "default"
        }
        return "xsite|$cleanTitle|$epPart"
    }

    suspend fun saveRememberedSubtitle(
        epKey: String,
        displayName: String,
        item: SubtitleSearchItem,
        cues: List<SubtitleCue>,
        offsetSec: Float
    ) = withContext(Dispatchers.IO) {
        if (epKey.isBlank() || cues.isEmpty()) return@withContext
        runCatching {
            val cuesArr = JSONArray()
            for (c in cues) {
                cuesArr.put(
                    JSONObject().apply {
                        put("s", c.startMs)
                        put("e", c.endMs)
                        put("t", c.text)
                    }
                )
            }
            val root = JSONObject().apply {
                put("displayName", displayName)
                put("offsetSec", offsetSec.toDouble())
                put("id", item.id)
                put("title", item.title)
                put("lang", item.lang)
                put("format", item.format)
                put("source", item.source)
                put("durationMs", item.durationMs)
                put("cues", cuesArr)
            }
            val file = subtitleCacheFile(epKey)
            val tmp = File(file.parentFile, "${file.name}.tmp")
            tmp.writeText(root.toString(), Charsets.UTF_8)
            if (file.exists()) file.delete()
            tmp.renameTo(file)
        }
    }

    suspend fun loadRememberedSubtitle(epKey: String): RememberedSubtitle? = withContext(Dispatchers.IO) {
        if (epKey.isBlank()) return@withContext null
        runCatching {
            val file = subtitleCacheFile(epKey)
            if (!file.exists() || file.length() <= 10L) return@withContext null
            val root = JSONObject(file.readText(Charsets.UTF_8))
            val name = root.optString("displayName").trim()
            val off = root.optDouble("offsetSec", 0.0).toFloat().let { if (it.isFinite()) it else 0f }
            val arr = root.optJSONArray("cues") ?: return@withContext null
            val cues = ArrayList<SubtitleCue>(arr.length())
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val s = o.optLong("s", 0L)
                val e = o.optLong("e", 0L)
                val t = o.optString("t")
                if (e > s && t.isNotBlank()) cues.add(SubtitleCue(s, e, t))
            }
            if (cues.isEmpty()) null else RememberedSubtitle(name, off, mergeSplitBilingualCues(cues))
        }.getOrNull()
    }

    fun updateRememberedOffset(epKey: String, offsetSec: Float) {
        if (epKey.isBlank()) return
        runCatching {
            val file = subtitleCacheFile(epKey)
            if (!file.exists()) return
            val root = JSONObject(file.readText(Charsets.UTF_8))
            root.put("offsetSec", offsetSec.let { if (it.isFinite()) it else 0f }.toDouble())
            file.writeText(root.toString(), Charsets.UTF_8)
        }
    }

    fun clearRememberedSubtitle(epKey: String) {
        if (epKey.isBlank()) return
        runCatching {
            val file = subtitleCacheFile(epKey)
            if (file.exists()) file.delete()
        }
    }
}
