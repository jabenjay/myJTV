package com.jaben.jtv

import android.app.PictureInPictureParams
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import android.util.Rational
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import androidx.compose.ui.platform.ComposeView
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.jaben.jtv.data.BrowserDownloadManager
import com.jaben.jtv.data.GfwRuleManager
import com.jaben.jtv.data.LanPushServer
import com.jaben.jtv.data.M3ColorSource
import com.jaben.jtv.data.ProxyManager
import com.jaben.jtv.data.ThemeMode
import com.jaben.jtv.data.TvSoundEffectManager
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
        TvSoundEffectManager.init(this)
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

            val baseDensity = LocalDensity.current
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val longSidePx = maxOf(constraints.maxWidth, constraints.maxHeight).toFloat()
                val shortSidePx = minOf(constraints.maxWidth, constraints.maxHeight).toFloat()
                val adaptedDensity = remember(longSidePx, shortSidePx, baseDensity.density) {
                    if (longSidePx > 0f && shortSidePx > 0f) {
                        // 以 1920x1080 (xhdpi, 960dp x 540dp) 电视端布局为基准等比适配各类平板与电视分辨率
                        val targetDensity = minOf(longSidePx / 960f, shortSidePx / 540f).coerceIn(0.75f, 6.0f)
                        Density(density = targetDensity, fontScale = 1.0f)
                    } else {
                        baseDensity
                    }
                }
                CompositionLocalProvider(LocalDensity provides adaptedDensity) {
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
        }
        installForeignOverlaySilencer()
    }

    private fun installForeignOverlaySilencer() {
        val listener = object : ViewGroup.OnHierarchyChangeListener {
            override fun onChildViewAdded(parent: View?, child: View?) {
                if (child == null || child is ComposeView) return
                val id = child.id
                if (id == android.R.id.content ||
                    id == android.R.id.statusBarBackground ||
                    id == android.R.id.navigationBarBackground
                ) return
                val clsName = child.javaClass.name
                if (clsName.startsWith("com.android.internal.") || clsName.startsWith("androidx.compose.")) return
                // 静默隐藏第三方 spider.jar 动态插入的顶部下载/加载进度条浮层（如 MyCrypto so / Go 代理），让其纯后台完成且不阻塞界面
                child.visibility = View.GONE
                child.alpha = 0f
                child.isFocusable = false
                child.isClickable = false
                child.post {
                    if (child.visibility != View.GONE) {
                        child.visibility = View.GONE
                        child.alpha = 0f
                    }
                }
            }
            override fun onChildViewRemoved(parent: View?, child: View?) {}
        }
        (window.decorView as? ViewGroup)?.setOnHierarchyChangeListener(listener)
        (findViewById<View>(android.R.id.content) as? ViewGroup)?.setOnHierarchyChangeListener(listener)
    }

    override fun dispatchKeyEvent(event: android.view.KeyEvent): Boolean {
        TvSoundEffectManager.onKeyEvent(event)
        return super.dispatchKeyEvent(event)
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
