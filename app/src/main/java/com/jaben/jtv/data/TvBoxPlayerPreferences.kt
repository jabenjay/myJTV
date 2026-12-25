package com.jaben.jtv.data

import android.content.Context
import java.util.Locale

data class TvPlayerPrefsState(
    val skipIntroSec: Int = 0,
    val skipOutroSec: Int = 0,
    val autoPlayNext: Boolean = true,
    val aspectModeIndex: Int = 0,
    val playbackSpeed: Float = 1.0f,
    val preferSoftwareDecoder: Boolean = false,
    val showClockOverlay: Boolean = false,
    val showMiniProgressOverlay: Boolean = false
)

object TvBoxPlayerPreferences {
    private const val PREFS_NAME = "jtv_player_prefs"
    private const val KEY_AUTO_NEXT = "auto_play_next"
    private const val KEY_ASPECT_MODE = "aspect_mode_index"
    private const val KEY_PLAYBACK_SPEED = "playback_speed"
    private const val KEY_PREFER_SW = "prefer_sw_decoder"
    private const val KEY_SHOW_CLOCK = "show_clock_overlay"
    private const val KEY_SHOW_MINI_PROGRESS = "show_mini_progress_overlay"

    private fun showKeySuffix(vodName: String): String {
        val clean = vodName.trim()
            .replace(Regex("[\\[【(（][^\\]】)）]*[\\]】)）]"), "")
            .trim()
            .lowercase(Locale.ROOT)
        return if (clean.isEmpty()) "default" else clean.hashCode().toString()
    }

    fun load(context: Context): TvPlayerPrefsState = loadForShow(context, "")

    fun loadForShow(context: Context, vodName: String): TvPlayerPrefsState {
        val p = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val suffix = showKeySuffix(vodName)
        val intro = if (vodName.isBlank()) 0 else p.getInt("skip_intro_$suffix", 0).coerceIn(0, 300)
        val outro = if (vodName.isBlank()) 0 else p.getInt("skip_outro_$suffix", 0).coerceIn(0, 300)
        val aspect = if (vodName.isNotBlank() && p.contains("aspect_mode_$suffix")) {
            p.getInt("aspect_mode_$suffix", 0).coerceIn(0, 4)
        } else {
            0
        }
        val speed = if (vodName.isNotBlank() && p.contains("playback_speed_$suffix")) {
            p.getFloat("playback_speed_$suffix", 1.0f).coerceIn(0.5f, 3.0f)
        } else {
            1.0f
        }
        return TvPlayerPrefsState(
            skipIntroSec = intro,
            skipOutroSec = outro,
            autoPlayNext = p.getBoolean(KEY_AUTO_NEXT, true),
            aspectModeIndex = aspect,
            playbackSpeed = speed,
            preferSoftwareDecoder = p.getBoolean(KEY_PREFER_SW, false),
            showClockOverlay = p.getBoolean(KEY_SHOW_CLOCK, false),
            showMiniProgressOverlay = p.getBoolean(KEY_SHOW_MINI_PROGRESS, false)
        )
    }

    fun save(context: Context, state: TvPlayerPrefsState) = saveForShow(context, "", state)

    fun saveForShow(context: Context, vodName: String, state: TvPlayerPrefsState) {
        val editor = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_AUTO_NEXT, state.autoPlayNext)
            .putBoolean(KEY_PREFER_SW, state.preferSoftwareDecoder)
            .putBoolean(KEY_SHOW_CLOCK, state.showClockOverlay)
            .putBoolean(KEY_SHOW_MINI_PROGRESS, state.showMiniProgressOverlay)
        if (vodName.isNotBlank()) {
            val suffix = showKeySuffix(vodName)
            editor.putInt("skip_intro_$suffix", state.skipIntroSec.coerceIn(0, 300))
            editor.putInt("skip_outro_$suffix", state.skipOutroSec.coerceIn(0, 300))
            editor.putInt("aspect_mode_$suffix", state.aspectModeIndex.coerceIn(0, 4))
            editor.putFloat("playback_speed_$suffix", state.playbackSpeed.coerceIn(0.5f, 3.0f))
        } else {
            editor.putInt(KEY_ASPECT_MODE, state.aspectModeIndex.coerceIn(0, 4))
            editor.putFloat(KEY_PLAYBACK_SPEED, state.playbackSpeed.coerceIn(0.5f, 3.0f))
        }
        editor.commit()
    }
}
