package com.jaben.jtv.data

import android.content.Context

data class TvPlayerPrefsState(
    val skipIntroSec: Int = 0,
    val skipOutroSec: Int = 0,
    val autoPlayNext: Boolean = true,
    val aspectModeIndex: Int = 0,
    val preferSoftwareDecoder: Boolean = false
)

object TvBoxPlayerPreferences {
    private const val PREFS_NAME = "jtv_player_prefs"
    private const val KEY_SKIP_INTRO = "skip_intro_sec"
    private const val KEY_SKIP_OUTRO = "skip_outro_sec"
    private const val KEY_AUTO_NEXT = "auto_play_next"
    private const val KEY_ASPECT_MODE = "aspect_mode_index"
    private const val KEY_PREFER_SW = "prefer_sw_decoder"

    fun load(context: Context): TvPlayerPrefsState {
        val p = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return TvPlayerPrefsState(
            skipIntroSec = p.getInt(KEY_SKIP_INTRO, 0).coerceIn(0, 300),
            skipOutroSec = p.getInt(KEY_SKIP_OUTRO, 0).coerceIn(0, 300),
            autoPlayNext = p.getBoolean(KEY_AUTO_NEXT, true),
            aspectModeIndex = p.getInt(KEY_ASPECT_MODE, 0).coerceIn(0, 4),
            preferSoftwareDecoder = p.getBoolean(KEY_PREFER_SW, false)
        )
    }

    fun save(context: Context, state: TvPlayerPrefsState) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putInt(KEY_SKIP_INTRO, state.skipIntroSec.coerceIn(0, 300))
            .putInt(KEY_SKIP_OUTRO, state.skipOutroSec.coerceIn(0, 300))
            .putBoolean(KEY_AUTO_NEXT, state.autoPlayNext)
            .putInt(KEY_ASPECT_MODE, state.aspectModeIndex.coerceIn(0, 4))
            .putBoolean(KEY_PREFER_SW, state.preferSoftwareDecoder)
            .apply()
    }
}
