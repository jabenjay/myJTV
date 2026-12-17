package com.jaben.jtv

import android.app.Activity
import android.app.Application
import android.os.Bundle
import java.lang.ref.WeakReference
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.memory.MemoryCache
import com.jaben.jtv.data.AppCacheCleaner
import com.jaben.jtv.data.AppLogManager
import com.jaben.jtv.data.LanPushServer
import com.jaben.jtv.data.TvThemeManager

class JtvApplication : Application(), ImageLoaderFactory {
    override fun onCreate() {
        super.onCreate()
        registerActivityLifecycleCallbacks(object : ActivityLifecycleCallbacks {
            override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) {
                currentActivityRef = WeakReference(activity)
            }
            override fun onActivityStarted(activity: Activity) {
                currentActivityRef = WeakReference(activity)
            }
            override fun onActivityResumed(activity: Activity) {
                currentActivityRef = WeakReference(activity)
            }
            override fun onActivityPaused(activity: Activity) {}
            override fun onActivityStopped(activity: Activity) {}
            override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) {}
            override fun onActivityDestroyed(activity: Activity) {
                if (currentActivityRef?.get() === activity) {
                    currentActivityRef = null
                }
            }
        })
        AppLogManager.init(this)
        TvThemeManager.init(this)
        val prevHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            val isMain = thread == android.os.Looper.getMainLooper().thread
            if (!isMain && throwable !is OutOfMemoryError && throwable !is StackOverflowError) {
                val sw = runCatching {
                    java.io.StringWriter().also { throwable.printStackTrace(java.io.PrintWriter(it)) }.toString()
                }.getOrDefault(throwable.message.orEmpty())
                val firstLines = sw.lineSequence().take(4).joinToString(" | ")
                runCatching {
                    AppLogManager.log("BG-THREAD-ERR", "${thread.name}: $firstLines")
                }
            } else {
                runCatching {
                    val sw = java.io.StringWriter().also { throwable.printStackTrace(java.io.PrintWriter(it)) }.toString()
                    java.io.File(filesDir, "last_crash.txt").writeText(
                        "Time: ${java.util.Date()}\nThread: ${thread.name}\n$sw"
                    )
                    AppLogManager.log("FATAL-CRASH", "${thread.name}: ${sw.lineSequence().take(5).joinToString(" | ")}")
                }
                prevHandler?.uncaughtException(thread, throwable)
            }
        }
        AppCacheCleaner.scheduleAutoCleanup(this)
        LanPushServer.start(this)
    }

    override fun newImageLoader(): ImageLoader {
        // 电视盒子内存普遍有限（1GB~2GB），严格限制图片内存缓存比例避免 OOM
        return ImageLoader.Builder(this)
            .memoryCache {
                MemoryCache.Builder(this)
                    .maxSizePercent(0.14)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(cacheDir.resolve("coil_poster_cache"))
                    .maxSizeBytes(64L * 1024L * 1024L)
                    .build()
            }
            .crossfade(false)
            .build()
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= TRIM_MEMORY_RUNNING_LOW) {
            runCatching { coil.Coil.imageLoader(this).memoryCache?.clear() }
        }
    }

    override fun onLowMemory() {
        super.onLowMemory()
        runCatching { coil.Coil.imageLoader(this).memoryCache?.clear() }
    }

    companion object {
        @Volatile
        private var currentActivityRef: WeakReference<Activity>? = null

        fun currentForegroundActivity(): Activity? {
            val act = currentActivityRef?.get() ?: return null
            return if (act.isFinishing || act.isDestroyed) null else act
        }
    }
}
