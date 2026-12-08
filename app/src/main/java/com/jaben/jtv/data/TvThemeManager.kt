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
