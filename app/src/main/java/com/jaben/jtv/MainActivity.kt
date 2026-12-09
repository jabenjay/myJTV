package com.jaben.jtv

import android.app.PictureInPictureParams
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import android.util.Rational
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.jaben.jtv.data.BrowserDownloadManager
import com.jaben.jtv.data.GfwRuleManager
import com.jaben.jtv.data.LanPushServer
import com.jaben.jtv.data.M3ColorSource
import com.jaben.jtv.data.ProxyManager
import com.jaben.jtv.data.ThemeMode
import com.jaben.jtv.data.UiStyle
import com.jaben.jtv.service.VideoPipState
import com.jaben.jtv.ui.screens.TvBoxScreen
import com.jaben.jtv.ui.theme.PocketToolboxTheme

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        enableEdgeToEdge()
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        applyTvImmersiveMode()
        LanPushServer.start(this)

        setContent {
            val downloadManager = remember {
                BrowserDownloadManager(
                    context = applicationContext,
                    proxyManager = ProxyManager(applicationContext, GfwRuleManager(applicationContext))
                )
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                LaunchedEffect(VideoPipState.isFloatingPlayerActive, VideoPipState.isPlaying) {
                    val params = PictureInPictureParams.Builder()
                        .setAspectRatio(Rational(16, 9))
                        .setAutoEnterEnabled(VideoPipState.isFloatingPlayerActive && VideoPipState.isPlaying)
                        .build()
                    runCatching { setPictureInPictureParams(params) }
                }
            }

            PocketToolboxTheme(
                themeMode = ThemeMode.DARK,
                uiStyle = UiStyle.MATERIAL,
                m3ColorSource = M3ColorSource.DEFAULT,
                glassOpacity = 0.85f,
                wallpaperSeedColor = null,
                hasCustomBackground = false
            ) {
                Surface(modifier = Modifier.fillMaxSize()) {
                    TvBoxScreen(
                        downloadManager = downloadManager,
                        onExitApp = { finish() }
                    )
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        if (requestedOrientation != ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE) {
            requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        }
        applyTvImmersiveMode()
        LanPushServer.refreshLanAddress()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            applyTvImmersiveMode()
        }
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (VideoPipState.isFloatingPlayerActive && VideoPipState.isPlaying &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
        ) {
            val params = PictureInPictureParams.Builder()
                .setAspectRatio(Rational(16, 9))
                .build()
            runCatching { enterPictureInPictureMode(params) }
        }
    }

    override fun onPictureInPictureModeChanged(
        isInPictureInPictureMode: Boolean,
        newConfig: Configuration
    ) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        VideoPipState.isInPipMode = isInPictureInPictureMode
    }

    private fun applyTvImmersiveMode() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowInsetsControllerCompat(window, window.decorView).apply {
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsetsCompat.Type.systemBars())
        }
    }
}
