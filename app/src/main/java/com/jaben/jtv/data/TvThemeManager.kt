package com.jaben.jtv.data

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

enum class TvThemePreset(
    val id: String,
    val displayName: String,
    val isDark: Boolean,
    val bgHex: Long,
    val surfaceHex: Long,
    val elevatedHex: Long,
    val accentHex: Long,
    val selectedHex: Long,
    val accentDeepHex: Long,
    val textPrimaryHex: Long,
    val textSecondaryHex: Long
) {
    // 4 款暗色主题：共用中性护眼深色底，仅重点色不同
    DARK_BLUE(
        id = "dark_blue",
        displayName = "深海幽蓝",
        isDark = true,
        bgHex = 0xFF0F131A,
        surfaceHex = 0xFF171C26,
        elevatedHex = 0xFF212836,
        accentHex = 0xFF38BDF8,
        selectedHex = 0xFF0EA5E9,
        accentDeepHex = 0xFF0284C7,
        textPrimaryHex = 0xFFE8EEF5,
        textSecondaryHex = 0xFF9AA8BC
    ),
    DARK_LIQUID_GLASS(
        id = "dark_liquid_glass",
        displayName = "液态黑玻",
        isDark = true,
        bgHex = 0xFF090B0F,
        surfaceHex = 0xFF141820,
        elevatedHex = 0xFF202632,
        accentHex = 0xFFE2E8F0,
        selectedHex = 0xFF94A3B8,
        accentDeepHex = 0xFF334155,
        textPrimaryHex = 0xFFF8FAFC,
        textSecondaryHex = 0xFF94A3B8
    ),
    DARK_PURPLE(
        id = "dark_purple",
        displayName = "暗夜紫罗兰",
        isDark = true,
        bgHex = 0xFF0F131A,
        surfaceHex = 0xFF171C26,
        elevatedHex = 0xFF212836,
        accentHex = 0xFFA78BFA,
        selectedHex = 0xFF8B5CF6,
        accentDeepHex = 0xFF7C3AED,
        textPrimaryHex = 0xFFE8EEF5,
        textSecondaryHex = 0xFF9AA8BC
    ),
    DARK_EMERALD(
        id = "dark_emerald",
        displayName = "极光墨绿",
        isDark = true,
        bgHex = 0xFF0F131A,
        surfaceHex = 0xFF171C26,
        elevatedHex = 0xFF212836,
        accentHex = 0xFF34D399,
        selectedHex = 0xFF10B981,
        accentDeepHex = 0xFF059669,
        textPrimaryHex = 0xFFE8EEF5,
        textSecondaryHex = 0xFF9AA8BC
    ),
    DARK_AMBER(
        id = "dark_amber",
        displayName = "黑金琥珀",
        isDark = true,
        bgHex = 0xFF0F131A,
        surfaceHex = 0xFF171C26,
        elevatedHex = 0xFF212836,
        accentHex = 0xFFFBBF24,
        selectedHex = 0xFFF59E0B,
        accentDeepHex = 0xFFD97706,
        textPrimaryHex = 0xFFE8EEF5,
        textSecondaryHex = 0xFF9AA8BC
    ),

    // 4 款亮色主题：共用柔和中性浅灰底，仅重点色不同
    LIGHT_BLUE(
        id = "light_blue",
        displayName = "晴空蔚蓝",
        isDark = false,
        bgHex = 0xFFEBEEF3,
        surfaceHex = 0xFFF7F9FC,
        elevatedHex = 0xFFE2E7F0,
        accentHex = 0xFF0284C7,
        selectedHex = 0xFF0EA5E9,
        accentDeepHex = 0xFF0369A1,
        textPrimaryHex = 0xFF161E29,
        textSecondaryHex = 0xFF475569
    ),
    LIGHT_MINT(
        id = "light_mint",
        displayName = "青柠薄荷",
        isDark = false,
        bgHex = 0xFFEBEEF3,
        surfaceHex = 0xFFF7F9FC,
        elevatedHex = 0xFFE2E7F0,
        accentHex = 0xFF059669,
        selectedHex = 0xFF10B981,
        accentDeepHex = 0xFF047857,
        textPrimaryHex = 0xFF161E29,
        textSecondaryHex = 0xFF475569
    ),
    LIGHT_WARM(
        id = "light_warm",
        displayName = "暖阳琥珀",
        isDark = false,
        bgHex = 0xFFEBEEF3,
        surfaceHex = 0xFFF7F9FC,
        elevatedHex = 0xFFE2E7F0,
        accentHex = 0xFFD97706,
        selectedHex = 0xFFF59E0B,
        accentDeepHex = 0xFFB45309,
        textPrimaryHex = 0xFF161E29,
        textSecondaryHex = 0xFF475569
    ),
    LIGHT_LAVENDER(
        id = "light_lavender",
        displayName = "淡雅丁香",
        isDark = false,
        bgHex = 0xFFEBEEF3,
        surfaceHex = 0xFFF7F9FC,
        elevatedHex = 0xFFE2E7F0,
        accentHex = 0xFF7C3AED,
        selectedHex = 0xFF8B5CF6,
        accentDeepHex = 0xFF6D28D9,
        textPrimaryHex = 0xFF161E29,
        textSecondaryHex = 0xFF475569
    ),
    LIGHT_LIQUID_GLASS(
        id = "light_liquid_glass",
        displayName = "液态白玻",
        isDark = false,
        bgHex = 0xFFF2F4F8,
        surfaceHex = 0xFFFFFFFF,
        elevatedHex = 0xFFE4E9F2,
        accentHex = 0xFF1E293B,
        selectedHex = 0xFF64748B,
        accentDeepHex = 0xFF0F172A,
        textPrimaryHex = 0xFF0F172A,
        textSecondaryHex = 0xFF475569
    );

    val bgColor: Color get() = Color(bgHex)
    val surfaceColor: Color get() = Color(surfaceHex)
    val elevatedColor: Color get() = Color(elevatedHex)
    val accentColor: Color get() = Color(accentHex)
    val selectedColor: Color get() = Color(selectedHex)
    val accentDeepColor: Color get() = Color(accentDeepHex)
    val textPrimaryColor: Color get() = Color(textPrimaryHex)
    val textSecondaryColor: Color get() = Color(textSecondaryHex)
    val isLiquidGlass: Boolean get() = this == DARK_LIQUID_GLASS || this == LIGHT_LIQUID_GLASS

    companion object {
        val darkPresets: List<TvThemePreset> get() = entries.filter { it.isDark }
        val lightPresets: List<TvThemePreset> get() = entries.filter { !it.isDark }

        fun fromId(id: String?, fallback: TvThemePreset): TvThemePreset {
            if (id == "dark_aurora") return DARK_LIQUID_GLASS
            if (id == "light_frost") return LIGHT_LIQUID_GLASS
            return entries.firstOrNull { it.id == id } ?: fallback
        }
    }
}

object TvThemeManager {
    private const val PREFS_NAME = "jools_tvbox_theme"
    private const val KEY_AUTO_SUNSET = "auto_sunset_enabled"
    private const val KEY_DARK_PRESET = "dark_preset_id"
    private const val KEY_LIGHT_PRESET = "light_preset_id"
    private const val KEY_MANUAL_PRESET = "manual_preset_id"
    private const val KEY_SUN_DATE = "sun_times_date"
    private const val KEY_SUNRISE_MIN = "sun_sunrise_min"
    private const val KEY_SUNSET_MIN = "sun_sunset_min"
    private const val KEY_LAST_LAT = "sun_last_lat"
    private const val KEY_LAST_LON = "sun_last_lon"

    @Volatile
    private var initialized = false

    private var cachedSunDate by mutableStateOf("")
    private var networkSunriseMin by mutableStateOf<Int?>(null)
    private var networkSunsetMin by mutableStateOf<Int?>(null)

    var autoSunsetEnabled by mutableStateOf(true)
        private set
    var darkPreset by mutableStateOf(TvThemePreset.DARK_BLUE)
        private set
    var lightPreset by mutableStateOf(TvThemePreset.LIGHT_BLUE)
        private set
    var manualPreset by mutableStateOf(TvThemePreset.DARK_BLUE)
        private set
    var activePreset by mutableStateOf(resolveActivePreset(true, TvThemePreset.DARK_BLUE, TvThemePreset.LIGHT_BLUE, TvThemePreset.DARK_BLUE))
        private set

    fun init(context: Context) {
        if (initialized) return
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        autoSunsetEnabled = prefs.getBoolean(KEY_AUTO_SUNSET, true)
        darkPreset = TvThemePreset.fromId(prefs.getString(KEY_DARK_PRESET, null), TvThemePreset.DARK_BLUE).let {
            if (it.isDark) it else TvThemePreset.DARK_BLUE
        }
        lightPreset = TvThemePreset.fromId(prefs.getString(KEY_LIGHT_PRESET, null), TvThemePreset.LIGHT_BLUE).let {
            if (!it.isDark) it else TvThemePreset.LIGHT_BLUE
        }
        manualPreset = TvThemePreset.fromId(prefs.getString(KEY_MANUAL_PRESET, null), TvThemePreset.DARK_BLUE)
        val savedDate = prefs.getString(KEY_SUN_DATE, "").orEmpty()
        val savedRise = prefs.getInt(KEY_SUNRISE_MIN, -1)
        val savedSet = prefs.getInt(KEY_SUNSET_MIN, -1)
        if (savedDate == todayDateKey() && savedRise in 0..1439 && savedSet in 0..1439 && savedSet > savedRise) {
            cachedSunDate = savedDate
            networkSunriseMin = savedRise
            networkSunsetMin = savedSet
        }
        activePreset = resolveActivePreset(autoSunsetEnabled, darkPreset, lightPreset, manualPreset)
        initialized = true
    }

    private fun todayDateKey(): String {
        val cal = Calendar.getInstance()
        return String.format(
            Locale.US,
            "%04d-%02d-%02d",
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.DAY_OF_MONTH)
        )
    }

    fun sunriseSunsetMinutes(month0Based: Int = Calendar.getInstance().get(Calendar.MONTH)): Pair<Int, Int> {
        val rise = networkSunriseMin
        val set = networkSunsetMin
        if (cachedSunDate == todayDateKey() && rise != null && set != null && set > rise) {
            return rise to set
        }
        return when (month0Based) {
            Calendar.DECEMBER, Calendar.JANUARY -> (7 * 60 + 10) to (17 * 60 + 20)
            Calendar.FEBRUARY, Calendar.NOVEMBER -> (6 * 60 + 50) to (17 * 60 + 45)
            Calendar.MARCH, Calendar.OCTOBER -> (6 * 60 + 15) to (18 * 60 + 15)
            Calendar.APRIL, Calendar.SEPTEMBER -> (5 * 60 + 45) to (18 * 60 + 40)
            Calendar.MAY, Calendar.AUGUST -> (5 * 60 + 20) to (19 * 60 + 5)
            else -> (5 * 60 + 5) to (19 * 60 + 25)
        }
    }

    private fun httpGetText(urlStr: String, timeoutMs: Int = 5_000): String? {
        return runCatching {
            val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                connectTimeout = timeoutMs
                readTimeout = timeoutMs
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", "JTV-AndroidTV/1.0")
                setRequestProperty("Accept", "application/json")
            }
            try {
                if (conn.responseCode in 200..299) {
                    conn.inputStream.bufferedReader().use { it.readText() }
                } else null
            } finally {
                conn.disconnect()
            }
        }.getOrNull()
    }

    private fun resolveApproxLatLon(context: Context): Pair<Double, Double>? {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val endpoints = listOf(
            "https://api.ip.sb/geoip",
            "https://ipwho.is/",
            "http://ip-api.com/json/?fields=status,lat,lon"
        )
        for (url in endpoints) {
            val raw = httpGetText(url, timeoutMs = 4_500) ?: continue
            val pair = runCatching {
                val obj = JSONObject(raw)
                val lat = when {
                    obj.has("latitude") -> obj.optDouble("latitude", Double.NaN)
                    obj.has("lat") -> obj.optDouble("lat", Double.NaN)
                    else -> Double.NaN
                }
                val lon = when {
                    obj.has("longitude") -> obj.optDouble("longitude", Double.NaN)
                    obj.has("lon") -> obj.optDouble("lon", Double.NaN)
                    else -> Double.NaN
                }
                if (!lat.isNaN() && !lon.isNaN() && lat in -85.0..85.0 && lon in -180.0..180.0) {
                    lat to lon
                } else null
            }.getOrNull()
            if (pair != null) {
                prefs.edit()
                    .putString(KEY_LAST_LAT, pair.first.toString())
                    .putString(KEY_LAST_LON, pair.second.toString())
                    .apply()
                return pair
            }
        }
        val savedLat = prefs.getString(KEY_LAST_LAT, null)?.toDoubleOrNull()
        val savedLon = prefs.getString(KEY_LAST_LON, null)?.toDoubleOrNull()
        if (savedLat != null && savedLon != null) return savedLat to savedLon
        return null
    }

    private fun parseLocalIsoMinutes(iso: String): Int? {
        val m = Regex("""T(\d{2}):(\d{2})""").find(iso) ?: return null
        val h = m.groupValues[1].toIntOrNull() ?: return null
        val min = m.groupValues[2].toIntOrNull() ?: return null
        if (h !in 0..23 || min !in 0..59) return null
        return h * 60 + min
    }

    private fun parseUtcIsoToLocalMinutes(iso: String): Int? {
        val normalized = iso.trim().replace("Z", "+0000")
            .replace(Regex("""([+-]\d{2}):(\d{2})$"""), "$1$2")
        val date = runCatching {
            val sdf = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssZ", Locale.US)
            sdf.timeZone = TimeZone.getTimeZone("UTC")
            sdf.parse(normalized)
        }.getOrNull() ?: return null
        val cal = Calendar.getInstance()
        cal.time = date
        return cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
    }

    /**
     * 每次启动时从网络获取当天实际日出/日落时间，更新后自动刷新明暗主题
     */
    suspend fun syncSunriseSunsetFromNetwork(context: Context) {
        val result = withContext(Dispatchers.IO) {
            val (lat, lon) = resolveApproxLatLon(context) ?: return@withContext null
            val latStr = String.format(Locale.US, "%.4f", lat)
            val lonStr = String.format(Locale.US, "%.4f", lon)

            // 1. Open-Meteo 实时获取当地今日日出日落
            val omUrl = "https://api.open-meteo.com/v1/forecast?latitude=$latStr&longitude=$lonStr&daily=sunrise,sunset&timezone=auto&forecast_days=1"
            val omRaw = httpGetText(omUrl, timeoutMs = 5_000)
            if (!omRaw.isNullOrBlank()) {
                val parsed = runCatching {
                    val daily = JSONObject(omRaw).optJSONObject("daily")
                    val riseStr = daily?.optJSONArray("sunrise")?.optString(0).orEmpty()
                    val setStr = daily?.optJSONArray("sunset")?.optString(0).orEmpty()
                    val r = parseLocalIsoMinutes(riseStr)
                    val s = parseLocalIsoMinutes(setStr)
                    if (r != null && s != null && s > r) r to s else null
                }.getOrNull()
                if (parsed != null) return@withContext parsed
            }

            // 2. 备用接口：sunrise-sunset.org（UTC 转本地时区）
            val ssUrl = "https://api.sunrise-sunset.org/json?lat=$latStr&lng=$lonStr&date=today&formatted=0"
            val ssRaw = httpGetText(ssUrl, timeoutMs = 5_000)
            if (!ssRaw.isNullOrBlank()) {
                val parsed = runCatching {
                    val res = JSONObject(ssRaw).optJSONObject("results")
                    val r = parseUtcIsoToLocalMinutes(res?.optString("sunrise").orEmpty())
                    val s = parseUtcIsoToLocalMinutes(res?.optString("sunset").orEmpty())
                    if (r != null && s != null && s > r) r to s else null
                }.getOrNull()
                if (parsed != null) return@withContext parsed
            }
            null
        } ?: return

        val today = todayDateKey()
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_SUN_DATE, today)
            .putInt(KEY_SUNRISE_MIN, result.first)
            .putInt(KEY_SUNSET_MIN, result.second)
            .apply()

        withContext(Dispatchers.Main) {
            cachedSunDate = today
            networkSunriseMin = result.first
            networkSunsetMin = result.second
            refreshAutoTheme()
        }
    }

    fun formatMinutes(totalMin: Int): String {
        val h = (totalMin / 60).coerceIn(0, 23)
        val m = (totalMin % 60).coerceIn(0, 59)
        return String.format(java.util.Locale.US, "%02d:%02d", h, m)
    }

    fun isNightNow(): Boolean {
        val cal = Calendar.getInstance()
        val nowMin = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
        val (sunriseMin, sunsetMin) = sunriseSunsetMinutes(cal.get(Calendar.MONTH))
        return nowMin >= sunsetMin || nowMin < sunriseMin
    }

    private fun resolveActivePreset(
        autoSunset: Boolean,
        dark: TvThemePreset,
        light: TvThemePreset,
        manual: TvThemePreset
    ): TvThemePreset {
        return if (autoSunset) {
            if (isNightNow()) dark else light
        } else {
            manual
        }
    }

    fun refreshAutoTheme() {
        val next = resolveActivePreset(autoSunsetEnabled, darkPreset, lightPreset, manualPreset)
        if (next != activePreset) {
            activePreset = next
        }
    }

    fun setAutoSunsetEnabled(context: Context, enabled: Boolean) {
        autoSunsetEnabled = enabled
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_AUTO_SUNSET, enabled).apply()
        refreshAutoTheme()
    }

    fun setDarkPreset(context: Context, preset: TvThemePreset) {
        if (!preset.isDark) return
        darkPreset = preset
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putString(KEY_DARK_PRESET, preset.id).apply()
        refreshAutoTheme()
    }

    fun setLightPreset(context: Context, preset: TvThemePreset) {
        if (preset.isDark) return
        lightPreset = preset
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putString(KEY_LIGHT_PRESET, preset.id).apply()
        refreshAutoTheme()
    }

    fun setManualPreset(context: Context, preset: TvThemePreset) {
        manualPreset = preset
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putString(KEY_MANUAL_PRESET, preset.id).apply()
        refreshAutoTheme()
    }
}
