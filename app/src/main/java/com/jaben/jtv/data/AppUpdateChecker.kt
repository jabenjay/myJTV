package com.jaben.jtv.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

enum class UpdateChannel(val key: String, val label: String) {
    RELEASE("release", "正式版"),
    ALL("all", "全部版本");

    companion object {
        fun fromKey(key: String?): UpdateChannel =
            entries.firstOrNull { it.key == key } ?: RELEASE
    }
}

sealed class UpdateCheckResult {
    data class UpToDate(val currentVersion: String) : UpdateCheckResult()
    data class UpdateAvailable(
        val currentVersion: String,
        val latestVersion: String,
        val releaseName: String,
        val releaseNotes: String,
        val downloadUrl: String
    ) : UpdateCheckResult()
    data class Error(val message: String) : UpdateCheckResult()
}

object AppUpdateChecker {
    const val REPO_URL = "https://github.com/jabenjay/myJTV"
    private const val RELEASES_LIST_API = "https://api.github.com/repos/jabenjay/myJTV/releases?per_page=20"
    private const val PREFS_NAME = "jtv_update_prefs"
    private const val KEY_CHANNEL = "update_channel"
    private const val KEY_IGNORED_VERSION = "ignored_update_version"
    private const val KEY_MUTED_CURRENT_VERSION = "muted_current_version"
    private const val KEY_PERMANENTLY_MUTED = "permanently_mute_updates"

    private fun normalizeVersionKey(version: String): String {
        return version.trim().removePrefix("v").removePrefix("V").lowercase()
    }

    fun getCurrentVersionName(context: Context): String {
        return runCatching {
            val pInfo = context.packageManager.getPackageInfo(context.packageName, 0)
            pInfo.versionName ?: "1.0.0"
        }.getOrDefault("1.0.0")
    }

    fun ignoreVersion(context: Context, version: String) {
        val key = normalizeVersionKey(version)
        if (key.isBlank()) return
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_IGNORED_VERSION, key)
            .apply()
    }

    fun isVersionIgnored(context: Context, version: String): Boolean {
        val key = normalizeVersionKey(version)
        if (key.isBlank()) return false
        val saved = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_IGNORED_VERSION, "")
            .orEmpty()
        return saved.isNotBlank() && saved == key
    }

    fun isCurrentVersionMuted(context: Context): Boolean {
        val cur = normalizeVersionKey(getCurrentVersionName(context))
        if (cur.isBlank()) return false
        val saved = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_MUTED_CURRENT_VERSION, "")
            .orEmpty()
        return saved.isNotBlank() && saved == cur
    }

    fun setCurrentVersionMuted(context: Context, muted: Boolean) {
        val cur = if (muted) normalizeVersionKey(getCurrentVersionName(context)) else ""
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_MUTED_CURRENT_VERSION, cur)
            .apply()
    }

    fun isUpdatePermanentlyMuted(context: Context): Boolean {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_PERMANENTLY_MUTED, false)
    }

    fun setUpdatePermanentlyMuted(context: Context, muted: Boolean) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_PERMANENTLY_MUTED, muted)
            .apply()
    }

    fun getSelectedChannel(context: Context): UpdateChannel {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return UpdateChannel.fromKey(prefs.getString(KEY_CHANNEL, UpdateChannel.RELEASE.key))
    }

    fun setSelectedChannel(context: Context, channel: UpdateChannel) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_CHANNEL, channel.key)
            .apply()
    }

    private fun isVersionNewer(latest: String, current: String): Boolean {
        fun parseParts(v: String): List<Int> {
            return normalizeVersionKey(v)
                .substringBefore('-')
                .split('.')
                .map { it.toIntOrNull() ?: 0 }
        }
        val l = parseParts(latest)
        val c = parseParts(current)
        val maxLen = maxOf(l.size, c.size)
        for (i in 0 until maxLen) {
            val lv = l.getOrElse(i) { 0 }
            val cv = c.getOrElse(i) { 0 }
            if (lv > cv) return true
            if (lv < cv) return false
        }
        return false
    }

    suspend fun checkLatestRelease(
        context: Context,
        channel: UpdateChannel = getSelectedChannel(context),
        respectIgnored: Boolean = false
    ): UpdateCheckResult = withContext(Dispatchers.IO) {
        val currentVersion = getCurrentVersionName(context)
        if (respectIgnored && (isUpdatePermanentlyMuted(context) || isCurrentVersionMuted(context))) {
            return@withContext UpdateCheckResult.UpToDate(currentVersion)
        }
        val candidateApiUrls = GitHubMirrorHelper.buildCandidateUrls(context, RELEASES_LIST_API)
        var bodyText: String? = null
        var lastErr = ""

        for (apiUrl in candidateApiUrls) {
            val res = runCatching {
                val conn = (URL(apiUrl).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 8_000
                    readTimeout = 10_000
                    setRequestProperty("Accept", "application/vnd.github+json")
                    setRequestProperty("User-Agent", "JTV-AndroidTV/$currentVersion")
                }
                try {
                    val code = conn.responseCode
                    if (code in 200..299) {
                        conn.inputStream.bufferedReader().use { it.readText() }
                    } else {
                        lastErr = "HTTP $code"
                        null
                    }
                } finally {
                    conn.disconnect()
                }
            }.getOrElse {
                lastErr = it.message ?: "网络请求失败"
                null
            }
            if (!res.isNullOrBlank()) {
                bodyText = res
                break
            }
        }

        if (bodyText.isNullOrBlank()) {
            return@withContext UpdateCheckResult.Error(lastErr.ifBlank { "无法连接更新服务器" })
        }

        return@withContext runCatching {
            val arr = JSONArray(bodyText)
            var matched: JSONObject? = null
            for (i in 0 until arr.length()) {
                val rel = arr.optJSONObject(i) ?: continue
                if (rel.optBoolean("draft", false)) continue
                val isPre = rel.optBoolean("prerelease", false)
                val tag = rel.optString("tag_name", "").lowercase()
                val ok = when (channel) {
                    UpdateChannel.RELEASE -> !isPre && !tag.contains("-beta") && !tag.contains("-pre") && !tag.contains("-debug")
                    UpdateChannel.ALL -> true
                }
                if (ok) {
                    matched = rel
                    break
                }
            }
            if (matched == null) {
                return@runCatching UpdateCheckResult.UpToDate(currentVersion)
            }
            val tagName = matched.optString("tag_name", "").trim()
            val latestVer = tagName.removePrefix("v").removePrefix("V")
            if (latestVer.isBlank() || !isVersionNewer(latestVer, currentVersion)) {
                return@runCatching UpdateCheckResult.UpToDate(currentVersion)
            }
            if (respectIgnored && isVersionIgnored(context, latestVer)) {
                return@runCatching UpdateCheckResult.UpToDate(currentVersion)
            }
            val assets = matched.optJSONArray("assets") ?: JSONArray()
            var apkUrl = ""
            for (j in 0 until assets.length()) {
                val a = assets.optJSONObject(j) ?: continue
                val name = a.optString("name", "")
                if (name.endsWith(".apk", ignoreCase = true)) {
                    apkUrl = a.optString("browser_download_url", "")
                    break
                }
            }
            if (apkUrl.isBlank()) {
                apkUrl = matched.optString("html_url", REPO_URL)
            }
            UpdateCheckResult.UpdateAvailable(
                currentVersion = currentVersion,
                latestVersion = latestVer,
                releaseName = matched.optString("name", tagName).ifBlank { "v$latestVer" },
                releaseNotes = (if (matched.isNull("body")) "" else matched.optString("body", "").trim()).takeIf { it.isNotBlank() && !it.equals("null", ignoreCase = true) } ?: "常规性能优化与体验提升",
                downloadUrl = apkUrl
            )
        }.getOrElse {
            UpdateCheckResult.Error(it.message ?: "解析版本信息失败")
        }
    }

    suspend fun downloadAndInstallApk(
        context: Context,
        downloadUrl: String,
        versionName: String,
        onProgress: (Float) -> Unit
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val outFile = File(context.cacheDir, "jtv_update_${normalizeVersionKey(versionName)}.apk")
            if (outFile.exists()) outFile.delete()
            val candidates = GitHubMirrorHelper.buildCandidateUrls(context, downloadUrl)
            var downloaded = false
            var lastErr: Throwable? = null
            for (cand in candidates) {
                val ok = runCatching {
                    val conn = (URL(cand).openConnection() as HttpURLConnection).apply {
                        instanceFollowRedirects = true
                        connectTimeout = 10_000
                        readTimeout = 30_000
                        setRequestProperty("User-Agent", "JTV-AndroidTV")
                    }
                    try {
                        if (conn.responseCode !in 200..299) {
                            throw IllegalStateException("HTTP ${conn.responseCode}")
                        }
                        val total = conn.contentLengthLong
                        conn.inputStream.use { ins ->
                            FileOutputStream(outFile).use { fos ->
                                val buf = ByteArray(16 * 1024)
                                var sum = 0L
                                while (true) {
                                    val r = ins.read(buf)
                                    if (r <= 0) break
                                    fos.write(buf, 0, r)
                                    sum += r
                                    if (total > 0L) {
                                        onProgress((sum.toFloat() / total.toFloat()).coerceIn(0f, 1f))
                                    }
                                }
                            }
                        }
                    } finally {
                        conn.disconnect()
                    }
                    outFile.exists() && outFile.length() > 100_000L
                }.onFailure { lastErr = it }.getOrDefault(false)
                if (ok) {
                    downloaded = true
                    break
                }
            }
            if (!downloaded) {
                throw lastErr ?: IllegalStateException("APK 下载失败，请稍后重试")
            }

            withContext(Dispatchers.Main) {
                val uri = FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.fileprovider",
                    outFile
                )
                val viewIntent = Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(uri, "application/vnd.android.package-archive")
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                val started = runCatching {
                    context.startActivity(viewIntent)
                    true
                }.getOrDefault(false)

                if (!started) {
                    @Suppress("DEPRECATION")
                    val pkgInstallIntent = Intent(Intent.ACTION_INSTALL_PACKAGE).apply {
                        data = uri
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    val fallbackStarted = runCatching {
                        context.startActivity(pkgInstallIntent)
                        true
                    }.getOrDefault(false)

                    if (!fallbackStarted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
                        !context.packageManager.canRequestPackageInstalls()
                    ) {
                        val permIntent = Intent(
                            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                            Uri.parse("package:${context.packageName}")
                        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        if (permIntent.resolveActivity(context.packageManager) != null) {
                            context.startActivity(permIntent)
                        } else {
                            throw IllegalStateException("系统未提供安装器，请手动开启未知来源安装权限")
                        }
                    } else if (!fallbackStarted) {
                        throw IllegalStateException("未找到可用的系统安装包管理器")
                    }
                }
            }
        }
    }
}
