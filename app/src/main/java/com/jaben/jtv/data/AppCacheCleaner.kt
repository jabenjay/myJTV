package com.jaben.jtv.data

import android.content.Context
import android.webkit.WebView
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

object AppCacheCleaner {
    private const val PREFS_NAME = "jools_cache_cleaner"
    private const val KEY_LAST_CLEAN_MS = "last_clean_ms"
    private const val AUTO_CLEAN_INTERVAL_MS = 24L * 60L * 60L * 1000L
    private const val MAX_CACHE_BYTES = 300L * 1024L * 1024L
    private const val TARGET_CACHE_BYTES = 150L * 1024L * 1024L
    private const val MAX_SPIDER_CACHE_BYTES = 150L * 1024L * 1024L
    private const val SHARE_EXPIRE_MS = 2L * 60L * 60L * 1000L
    private const val TOOL_TEMP_EXPIRE_MS = 2L * 60L * 60L * 1000L
    private const val DL_PART_EXPIRE_MS = 24L * 60L * 60L * 1000L
    private const val SPIDER_CACHE_EXPIRE_MS = 14L * 24L * 60L * 60L * 1000L

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun scheduleAutoCleanup(context: Context) {
        val appCtx = context.applicationContext
        scope.launch {
            // 每次启动立即清理全部已下载的安装包及残留更新临时文件
            runCatching { cleanupDownloadedApks(appCtx) }
            runCatching { cleanupIfNeeded(appCtx) }
        }
    }

    fun cleanupDownloadedApks(context: Context): Long {
        val appCtx = context.applicationContext
        var freed = 0L
        val roots = listOfNotNull(
            appCtx.cacheDir,
            appCtx.externalCacheDir,
            appCtx.filesDir,
            File(appCtx.cacheDir, "updates"),
            File(appCtx.filesDir, "updates")
        )
        roots.forEach { root ->
            if (!root.exists()) return@forEach
            root.listFiles()?.forEach { f ->
                val lower = f.name.lowercase()
                if (f.isFile && (lower.endsWith(".apk") || lower.endsWith(".apk.part") || (lower.startsWith("jtv_update_") && lower.endsWith(".tmp")))) {
                    val len = f.length()
                    if (runCatching { f.delete() }.getOrDefault(false)) {
                        freed += len
                    }
                }
            }
        }
        return freed
    }

    fun cleanupIfNeeded(context: Context) {
        val appCtx = context.applicationContext
        val prefs = appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val now = System.currentTimeMillis()
        val lastClean = prefs.getLong(KEY_LAST_CLEAN_MS, 0L)
        val currentSize = calculateCacheSizeBytes(appCtx)
        if (now - lastClean < AUTO_CLEAN_INTERVAL_MS && currentSize < MAX_CACHE_BYTES) {
            return
        }

        cleanupExpiredTemp(appCtx, now)

        val afterSize = calculateCacheSizeBytes(appCtx)
        if (afterSize > MAX_CACHE_BYTES) {
            pruneOldestCacheFiles(appCtx, afterSize - TARGET_CACHE_BYTES)
        }

        prefs.edit().putLong(KEY_LAST_CLEAN_MS, now).apply()
    }

    fun calculateCacheSizeBytes(context: Context): Long {
        val appCtx = context.applicationContext
        var total = dirSize(appCtx.cacheDir)
        appCtx.externalCacheDir?.let { total += dirSize(it) }
        return total
    }

    suspend fun clearAllCache(context: Context): Long = withContext(Dispatchers.IO) {
        val appCtx = context.applicationContext
        val before = calculateCacheSizeBytes(appCtx)
        val activePaths = emptySet<String>()

        deleteChildrenExcept(appCtx.cacheDir, activePaths)
        appCtx.externalCacheDir?.let { deleteChildrenExcept(it, activePaths) }

        withContext(Dispatchers.Main) {
            runCatching {
                WebView(appCtx).apply {
                    clearCache(true)
                    destroy()
                }
            }
        }

        appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putLong(KEY_LAST_CLEAN_MS, System.currentTimeMillis())
            .apply()

        val after = calculateCacheSizeBytes(appCtx)
        (before - after).coerceAtLeast(0L)
    }

    private fun cleanupExpiredTemp(context: Context, now: Long) {
        val activePaths = emptySet<String>()

        // 1. 分享导入临时目录 (>2h 且非当前待处理文件)
        val incomingDir = File(context.cacheDir, "incoming_share")
        if (incomingDir.exists()) {
            incomingDir.listFiles()?.forEach { sub ->
                if (now - sub.lastModified() > SHARE_EXPIRE_MS && !containsActivePath(sub, activePaths)) {
                    runCatching { sub.deleteRecursively() }
                }
            }
        }

        // 2. 格式工厂 / 文件压缩临时输出 (>2h)
        listOf("format_factory_out", "compressor_out").forEach { name ->
            val dir = File(context.cacheDir, name)
            if (dir.exists()) {
                dir.listFiles()?.forEach { f ->
                    if (now - f.lastModified() > TOOL_TEMP_EXPIRE_MS) {
                        runCatching { f.deleteRecursively() }
                    }
                }
            }
        }

        // 3. 清理全部安装包与临时文件
        cleanupDownloadedApks(context)

        // 3b. 清理超过 7 天的旧爬虫脚本/JAR缓存（总体积超 80MB 时按最久未使用裁剪）
        val spiderDirs = listOf("tvbox_spiders", "tvbox_spiders_opt", "tvbox_py_spiders", "tvbox_js_spiders")
            .map { File(context.codeCacheDir, it) }
            .filter { it.exists() }
        var spiderTotal = 0L
        val spiderFiles = mutableListOf<File>()
        spiderDirs.forEach { d ->
            collectFiles(d, spiderFiles)
        }
        spiderFiles.forEach { f ->
            if (now - f.lastModified() > SPIDER_CACHE_EXPIRE_MS) {
                runCatching { f.delete() }
            } else {
                spiderTotal += f.length()
            }
        }
        if (spiderTotal > MAX_SPIDER_CACHE_BYTES) {
            spiderFiles.filter { it.exists() }.sortedBy { it.lastModified() }.forEach { f ->
                if (spiderTotal <= MAX_SPIDER_CACHE_BYTES / 2) return@forEach
                val len = f.length()
                if (runCatching { f.delete() }.getOrDefault(false)) {
                    spiderTotal -= len
                }
            }
        }

        // 4. 浏览器 / 全能下载器残留分片 (>24h)
        val browserDl = File(context.cacheDir, "browser_dl")
        if (browserDl.exists()) {
            browserDl.listFiles()?.forEach { f ->
                if (now - f.lastModified() > DL_PART_EXPIRE_MS) {
                    runCatching { f.deleteRecursively() }
                }
            }
        }
        context.cacheDir.listFiles()?.forEach { f ->
            if (f.isDirectory && f.name.startsWith("udl_") && now - f.lastModified() > DL_PART_EXPIRE_MS) {
                runCatching { f.deleteRecursively() }
            }
        }
    }

    private fun pruneOldestCacheFiles(context: Context, bytesToFree: Long) {
        if (bytesToFree <= 0L) return
        val activePaths = emptySet<String>()
        val files = mutableListOf<File>()
        listOfNotNull(context.cacheDir, context.externalCacheDir).forEach { root ->
            collectFiles(root, files)
        }
        files.sortBy { it.lastModified() }

        var freed = 0L
        for (f in files) {
            if (freed >= bytesToFree) break
            if (activePaths.contains(f.absolutePath)) continue
            val len = f.length()
            if (runCatching { f.delete() }.getOrDefault(false)) {
                freed += len
            }
        }
    }

    private fun collectFiles(dir: File, out: MutableList<File>) {
        val list = dir.listFiles() ?: return
        for (item in list) {
            if (item.isDirectory) {
                collectFiles(item, out)
            } else if (item.isFile) {
                out.add(item)
            }
        }
    }

    private fun deleteChildrenExcept(dir: File, activePaths: Set<String>) {
        dir.listFiles()?.forEach { child ->
            if (!containsActivePath(child, activePaths)) {
                runCatching { child.deleteRecursively() }
            }
        }
    }

    private fun containsActivePath(file: File, activePaths: Set<String>): Boolean {
        if (activePaths.isEmpty()) return false
        val prefix = file.absolutePath
        return activePaths.any { it == prefix || it.startsWith("$prefix/") }
    }

    private fun dirSize(file: File?): Long {
        if (file == null || !file.exists()) return 0L
        if (file.isFile) return file.length()
        var sum = 0L
        file.listFiles()?.forEach { child ->
            sum += dirSize(child)
        }
        return sum
    }
}
