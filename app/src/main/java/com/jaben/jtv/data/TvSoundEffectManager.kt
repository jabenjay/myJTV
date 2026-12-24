package com.jaben.jtv.data

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import android.os.SystemClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.io.File
import java.io.FileOutputStream
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/**
 * 遥控器焦点移动音效管理器：
 * - 使用内存合成的轻量级 16ms 柔和木鱼/清脆短音 WAV，加载至 SoundPool 零延迟播放；
 * - 不依赖系统“触摸提示音”开关，确保电视盒子与平板均可稳定发声；
 * - 支持在「设置与关于」中随时开启或关闭，并持久化保存。
 */
object TvSoundEffectManager {
    private const val PREF_NAME = "jtv_ui_prefs"
    private const val KEY_ENABLED = "sound_effect_enabled"
    private const val MIN_INTERVAL_MS = 85L
    private const val NAV_KEY_WINDOW_MS = 320L

    var enabled by mutableStateOf(true)
        private set

    @Volatile
    private var initialized = false
    @Volatile
    private var soundPool: SoundPool? = null
    @Volatile
    private var tickSoundId: Int = 0
    @Volatile
    private var soundLoaded = false
    @Volatile
    private var lastPlayUptimeMs = 0L
    @Volatile
    private var lastNavKeyUptimeMs = 0L
    @Volatile
    private var lastNavKeyEventTimeMs = -1L
    @Volatile
    private var navKeySoundConsumed = true
    @Volatile
    private var suppressUntilUptimeMs = 0L

    fun init(context: Context) {
        val appCtx = context.applicationContext
        val prefs = appCtx.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        enabled = prefs.getBoolean(KEY_ENABLED, true)
        if (initialized) return
        synchronized(this) {
            if (initialized) return
            initialized = true
            runCatching {
                val attrs = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
                val pool = SoundPool.Builder()
                    .setMaxStreams(2)
                    .setAudioAttributes(attrs)
                    .build()
                pool.setOnLoadCompleteListener { _, sampleId, status ->
                    if (status == 0 && sampleId == tickSoundId) {
                        soundLoaded = true
                    }
                }
                val wavFile = File(appCtx.cacheDir, "jtv_focus_tick.wav")
                if (!wavFile.exists() || wavFile.length() < 100L) {
                    writeSoftTickWav(wavFile)
                }
                tickSoundId = pool.load(wavFile.absolutePath, 1)
                soundPool = pool
            }
        }
    }

    fun setEnabled(context: Context, isEnabled: Boolean) {
        enabled = isEnabled
        context.applicationContext
            .getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_ENABLED, isEnabled)
            .apply()
        if (isEnabled) {
            init(context)
        }
    }

    fun onKeyEvent(event: android.view.KeyEvent) {
        if (event.action != android.view.KeyEvent.ACTION_DOWN) return
        if (event.eventTime == lastNavKeyEventTimeMs) return
        val code = event.keyCode
        val isNavKey = code == android.view.KeyEvent.KEYCODE_DPAD_UP ||
            code == android.view.KeyEvent.KEYCODE_DPAD_DOWN ||
            code == android.view.KeyEvent.KEYCODE_DPAD_LEFT ||
            code == android.view.KeyEvent.KEYCODE_DPAD_RIGHT ||
            code == android.view.KeyEvent.KEYCODE_TAB
        if (isNavKey) {
            lastNavKeyEventTimeMs = event.eventTime
            lastNavKeyUptimeMs = SystemClock.uptimeMillis()
            navKeySoundConsumed = false
        } else {
            // 确认、返回、菜单等非方向键不触发焦点移动提示音
            navKeySoundConsumed = true
            lastNavKeyUptimeMs = 0L
        }
    }

    fun suppressFor(durationMs: Long) {
        val until = SystemClock.uptimeMillis() + durationMs.coerceAtLeast(0L)
        if (until > suppressUntilUptimeMs) {
            suppressUntilUptimeMs = until
        }
        navKeySoundConsumed = true
    }

    fun playMoveTick(context: Context? = null) {
        if (!enabled) return
        if (!initialized && context != null) {
            init(context)
        }
        val pool = soundPool ?: return
        if (!soundLoaded || tickSoundId == 0) return
        val now = SystemClock.uptimeMillis()
        if (now < suppressUntilUptimeMs) return
        if (navKeySoundConsumed) return
        if (lastNavKeyUptimeMs == 0L || now - lastNavKeyUptimeMs > NAV_KEY_WINDOW_MS) return
        if (now - lastPlayUptimeMs < MIN_INTERVAL_MS) return
        navKeySoundConsumed = true
        lastPlayUptimeMs = now
        runCatching {
            pool.play(tickSoundId, 0.36f, 0.36f, 1, 0, 1.0f)
        }
    }

    private fun writeSoftTickWav(outFile: File) {
        val sampleRate = 24000
        val durationMs = 16
        val numSamples = (sampleRate * durationMs) / 1000
        val dataSize = numSamples * 2
        val totalSize = 44 + dataSize
        val buf = ByteArray(totalSize)

        fun putStr(offset: Int, s: String) {
            for (i in s.indices) buf[offset + i] = s[i].code.toByte()
        }
        fun putIntLE(offset: Int, v: Int) {
            buf[offset] = (v and 0xFF).toByte()
            buf[offset + 1] = ((v ushr 8) and 0xFF).toByte()
            buf[offset + 2] = ((v ushr 16) and 0xFF).toByte()
            buf[offset + 3] = ((v ushr 24) and 0xFF).toByte()
        }
        fun putShortLE(offset: Int, v: Int) {
            buf[offset] = (v and 0xFF).toByte()
            buf[offset + 1] = ((v ushr 8) and 0xFF).toByte()
        }

        putStr(0, "RIFF")
        putIntLE(4, totalSize - 8)
        putStr(8, "WAVE")
        putStr(12, "fmt ")
        putIntLE(16, 16)
        putShortLE(20, 1) // PCM
        putShortLE(22, 1) // Mono
        putIntLE(24, sampleRate)
        putIntLE(28, sampleRate * 2)
        putShortLE(32, 2)
        putShortLE(34, 16)
        putStr(36, "data")
        putIntLE(40, dataSize)

        for (i in 0 until numSamples) {
            val t = i.toDouble() / sampleRate
            val env = exp(-t * 260.0) * (1.0 - exp(-t * 2200.0))
            val freq = 760.0 - (t * 14000.0).coerceAtMost(260.0)
            val sample = (sin(2.0 * PI * freq * t) * env * 14000.0)
                .toInt()
                .coerceIn(-32767, 32767)
            putShortLE(44 + i * 2, sample)
        }

        FileOutputStream(outFile).use { it.write(buf) }
    }
}
