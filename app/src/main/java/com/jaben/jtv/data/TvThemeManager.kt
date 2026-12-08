package com.jaben.jtv.data

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import java.util.Calendar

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
    // 4 款影院级护眼暗色主题（柔和深灰蓝/暮紫/墨绿/暖咖底色 + 低刺眼柔光焦点）
    DARK_BLUE(
        id = "dark_blue",
        displayName = "深海幽蓝",
        isDark = true,
        bgHex = 0xFF0D131F,
        surfaceHex = 0xFF151E2E,
        elevatedHex = 0xFF1E293D,
        accentHex = 0xFF56CCF2,
        selectedHex = 0xFF2D9CDB,
        accentDeepHex = 0xFF1B6CA8,
        textPrimaryHex = 0xFFE8EFF7,
        textSecondaryHex = 0xFF9FB0C7
    ),
    DARK_PURPLE(
        id = "dark_purple",
        displayName = "暗夜紫罗兰",
        isDark = true,
        bgHex = 0xFF120F1D,
        surfaceHex = 0xFF1B172B,
        elevatedHex = 0xFF26213B,
        accentHex = 0xFFB79CED,
        selectedHex = 0xFF8E6CEF,
        accentDeepHex = 0xFF6B4CD1,
        textPrimaryHex = 0xFFECE9F7,
        textSecondaryHex = 0xFFAFA8CC
    ),
    DARK_EMERALD(
        id = "dark_emerald",
        displayName = "极光墨绿",
        isDark = true,
        bgHex = 0xFF0C1715,
        surfaceHex = 0xFF132420,
        elevatedHex = 0xFF1C332D,
        accentHex = 0xFF52D1A6,
        selectedHex = 0xFF2CA57D,
        accentDeepHex = 0xFF1E7E5F,
        textPrimaryHex = 0xFFE6F2EE,
        textSecondaryHex = 0xFF9CB8AF
    ),
    DARK_AMBER(
        id = "dark_amber",
        displayName = "黑金琥珀",
        isDark = true,
        bgHex = 0xFF17130E,
        surfaceHex = 0xFF221C15,
        elevatedHex = 0xFF2F261D,
        accentHex = 0xFFF2C166,
        selectedHex = 0xFFD99B38,
        accentDeepHex = 0xFFB4781E,
        textPrimaryHex = 0xFFF2ECE4,
        textSecondaryHex = 0xFFBDB2A4
    ),

    // 4 款大屏低眩光柔光亮色主题（摒弃刺眼纯白，采用雾蓝/青瓷/暖纸/藕荷护眼底色）
    LIGHT_BLUE(
        id = "light_blue",
        displayName = "晴空蔚蓝",
        isDark = false,
        bgHex = 0xFFE7EEF5,
        surfaceHex = 0xFFF2F6FA,
        elevatedHex = 0xFFDCE6F2,
        accentHex = 0xFF1D6FA5,
        selectedHex = 0xFF2B82BE,
        accentDeepHex = 0xFF165B8A,
        textPrimaryHex = 0xFF162231,
        textSecondaryHex = 0xFF43556B
    ),
    LIGHT_MINT(
        id = "light_mint",
        displayName = "青柠薄荷",
        isDark = false,
        bgHex = 0xFFE6F0EB,
        surfaceHex = 0xFFF1F7F4,
        elevatedHex = 0xFFD7E8DF,
        accentHex = 0xFF1F7A5C,
        selectedHex = 0xFF2A916E,
        accentDeepHex = 0xFF176148,
        textPrimaryHex = 0xFF132A22,
        textSecondaryHex = 0xFF3E594F
    ),
    LIGHT_WARM(
        id = "light_warm",
        displayName = "暖阳米白",
        isDark = false,
        bgHex = 0xFFF0EAE0,
        surfaceHex = 0xFFF7F3EC,
        elevatedHex = 0xFFE6DEC9,
        accentHex = 0xFFB56A1E,
        selectedHex = 0xFFCC7E2B,
        accentDeepHex = 0xFF945414,
        textPrimaryHex = 0xFF2A231D,
        textSecondaryHex = 0xFF5C5045
    ),
    LIGHT_LAVENDER(
        id = "light_lavender",
        displayName = "淡雅丁香",
        isDark = false,
        bgHex = 0xFFECE9F5,
        surfaceHex = 0xFFF5F3FA,
        elevatedHex = 0xFFE0DAEE,
        accentHex = 0xFF6443B0,
        selectedHex = 0xFF7956C7,
        accentDeepHex = 0xFF523496,
        textPrimaryHex = 0xFF211B36,
        textSecondaryHex = 0xFF4F466E
    );

    val bgColor: Color get() = Color(bgHex)
    val surfaceColor: Color get() = Color(surfaceHex)
    val elevatedColor: Color get() = Color(elevatedHex)
    val accentColor: Color get() = Color(accentHex)
    val selectedColor: Color get() = Color(selectedHex)
    val accentDeepColor: Color get() = Color(accentDeepHex)
    val textPrimaryColor: Color get() = Color(textPrimaryHex)
    val textSecondaryColor: Color get() = Color(textSecondaryHex)

    companion object {
        val darkPresets: List<TvThemePreset> get() = entries.filter { it.isDark }
        val lightPresets: List<TvThemePreset> get() = entries.filter { !it.isDark }

        fun fromId(id: String?, fallback: TvThemePreset): TvThemePreset {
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

    @Volatile
    private var initialized = false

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
        activePreset = resolveActivePreset(autoSunsetEnabled, darkPreset, lightPreset, manualPreset)
        initialized = true
    }

    fun sunriseSunsetMinutes(month0Based: Int = Calendar.getInstance().get(Calendar.MONTH)): Pair<Int, Int> {
        return when (month0Based) {
            Calendar.DECEMBER, Calendar.JANUARY -> (7 * 60 + 10) to (17 * 60 + 20)
            Calendar.FEBRUARY, Calendar.NOVEMBER -> (6 * 60 + 50) to (17 * 60 + 45)
            Calendar.MARCH, Calendar.OCTOBER -> (6 * 60 + 15) to (18 * 60 + 15)
            Calendar.APRIL, Calendar.SEPTEMBER -> (5 * 60 + 45) to (18 * 60 + 40)
            Calendar.MAY, Calendar.AUGUST -> (5 * 60 + 20) to (19 * 60 + 5)
            else -> (5 * 60 + 5) to (19 * 60 + 25)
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
