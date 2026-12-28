package com.jaben.jtv.ui.screens

import com.jaben.jtv.data.OpenListPosterScraper

import com.jaben.jtv.data.LanPushEvent
import com.jaben.jtv.data.AppUpdateChecker
import com.jaben.jtv.data.LanPushServer
import com.jaben.jtv.data.UpdateCheckResult
import com.jaben.jtv.data.CloudDriveType
import com.jaben.jtv.data.TvBoxCloudDriveAuthManager
import com.jaben.jtv.data.TvBoxPlayerPreferences
import com.jaben.jtv.data.TvPlayerPrefsState
import com.jaben.jtv.tools.qr.QrCodeHelper
import com.jaben.jtv.ui.components.TvActionButton
import com.jaben.jtv.data.TvThemeManager
import com.jaben.jtv.ui.components.TvBgColor
import com.jaben.jtv.ui.components.TvTextPrimary
import com.jaben.jtv.ui.components.TvTextSecondary
import com.jaben.jtv.ui.components.TvFocusBorderColor
import com.jaben.jtv.ui.components.TvIsDarkTheme
import com.jaben.jtv.ui.components.TvFocusCard
import com.jaben.jtv.ui.components.TvSingleLineText
import com.jaben.jtv.ui.components.TvSurfaceDark
import com.jaben.jtv.ui.components.TvBorderSubtle
import com.jaben.jtv.ui.components.TvSurfaceElevated
import com.jaben.jtv.ui.components.TvSurfaceSelected
import com.jaben.jtv.ui.components.isDpadConfirmKey
import androidx.compose.foundation.focusable
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type

import com.jaben.jtv.ui.components.FilePreviewThumbnail
import com.jaben.jtv.ui.components.isolatedVerticalBounce
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.view.ViewGroup
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.withFrameNanos
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.zIndex
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.window.PopupProperties
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.SeekParameters
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.extractor.DefaultExtractorsFactory
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.jaben.jtv.data.DanmakuAnimeResult
import com.jaben.jtv.data.DanmakuComment
import com.jaben.jtv.data.DanmakuEpisodeResult
import com.jaben.jtv.data.DanmakuSettings
import com.jaben.jtv.data.TvBoxDanmakuManager
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import com.jaben.jtv.data.GfwRuleManager
import com.jaben.jtv.data.VodEpisode
import com.jaben.jtv.data.VodPlayLine
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material3.Checkbox
import androidx.compose.runtime.withFrameMillis
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import com.jaben.jtv.data.BrowserDownloadManager
import com.jaben.jtv.data.DownloadStatus
import com.jaben.jtv.data.DownloadTaskItem
import com.jaben.jtv.data.ProxyManager
import java.io.File
import com.jaben.jtv.data.TvBoxParsedConfig
import com.jaben.jtv.data.TvBoxRepoEntry
import com.jaben.jtv.data.TvBoxRepository
import com.jaben.jtv.data.TvBoxSite
import com.jaben.jtv.data.TvBoxSubscription
import com.jaben.jtv.data.TvBoxWatchHistory
import com.jaben.jtv.data.VodCategory
import com.jaben.jtv.data.VodDetail
import com.jaben.jtv.data.VodItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale
import kotlin.math.roundToInt
import androidx.compose.ui.platform.LocalConfiguration

private val tvBoxImageCache = object : android.util.LruCache<String, Bitmap>(36) {}
private val tvBoxTitlePosterCache = object : android.util.LruCache<String, Bitmap>(24) {}
private val tvBoxPosterFetchSem = kotlinx.coroutines.sync.Semaphore(3)
private val tvBoxPosterOkClient by lazy {
    val trustAll = arrayOf<javax.net.ssl.TrustManager>(object : javax.net.ssl.X509TrustManager {
        override fun checkClientTrusted(chain: Array<java.security.cert.X509Certificate>?, authType: String?) {}
        override fun checkServerTrusted(chain: Array<java.security.cert.X509Certificate>?, authType: String?) {}
        override fun getAcceptedIssuers(): Array<java.security.cert.X509Certificate> = emptyArray()
    })
    val sslCtx = runCatching {
        javax.net.ssl.SSLContext.getInstance("TLS").apply {
            init(null, trustAll, java.security.SecureRandom())
        }
    }.getOrNull()
    okhttp3.OkHttpClient.Builder()
        .connectionPool(okhttp3.ConnectionPool(16, 30, java.util.concurrent.TimeUnit.SECONDS))
        .connectTimeout(4, java.util.concurrent.TimeUnit.SECONDS)
        .readTimeout(5, java.util.concurrent.TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .apply {
            if (sslCtx != null) {
                sslSocketFactory(sslCtx.socketFactory, trustAll[0] as javax.net.ssl.X509TrustManager)
                hostnameVerifier { _, _ -> true }
            }
        }
        .build()
}

private suspend fun executePosterCallBytes(req: okhttp3.Request): ByteArray? =
    kotlinx.coroutines.suspendCancellableCoroutine { cont ->
        val call = tvBoxPosterOkClient.newCall(req)
        cont.invokeOnCancellation { runCatching { call.cancel() } }
        call.enqueue(object : okhttp3.Callback {
            override fun onFailure(call: okhttp3.Call, e: java.io.IOException) {
                if (cont.isActive) cont.resumeWith(Result.success(null))
            }
            override fun onResponse(call: okhttp3.Call, response: okhttp3.Response) {
                response.use { resp ->
                    val data = if (resp.isSuccessful) {
                        runCatching {
                            val body = resp.body ?: return@runCatching null
                            val maxBytes = 3 * 1024 * 1024
                            if (body.contentLength() > maxBytes) return@runCatching null
                            val baos = java.io.ByteArrayOutputStream()
                            val buf = ByteArray(16384)
                            body.byteStream().use { ins ->
                                var total = 0
                                while (true) {
                                    val n = ins.read(buf)
                                    if (n <= 0) break
                                    total += n
                                    if (total > maxBytes) return@runCatching null
                                    baos.write(buf, 0, n)
                                }
                            }
                            baos.toByteArray()
                        }.getOrNull()
                    } else null
                    if (cont.isActive) cont.resumeWith(Result.success(data))
                }
            }
        })
    }
private val tvBoxScrapedUrlCache = java.util.concurrent.ConcurrentHashMap<String, String>()
private val tvBoxActivePlayHeaders = java.util.concurrent.atomic.AtomicReference<Map<String, String>>(emptyMap())

private fun cleanPosterQueryTitle(raw: String?): String {
    if (raw.isNullOrBlank()) return ""
    return raw.trim()
        .replace(Regex("\\[[^\\]]*\\]|【[^】]*】|\\([^)]*\\)|（[^）]*）"), " ")
        .replace(Regex("\\b(4k|2k|1080p|720p|hd|bd|ts|tc|国语|粤语|中字|双语|抢先版|完结)\\b", RegexOption.IGNORE_CASE), " ")
        .replace(Regex("\\s+"), " ")
        .trim()
}

private fun scrapePosterUrlMultiChannel(title: String): String? {
    val clean = cleanPosterQueryTitle(title)
    if (clean.isBlank()) return null
    tvBoxScrapedUrlCache[clean]?.let { return it.ifBlank { null } }

    val baseNoSeason = clean.replace(Regex("第[一二三四五六七八九十百0-9]+[季部辑].*$"), "").trim()
    val queries = listOf(clean, baseNoSeason).filter { it.isNotBlank() }.distinct()

    fun httpText(urlStr: String, referer: String? = null): String? = runCatching {
        val rb = okhttp3.Request.Builder()
            .url(urlStr)
            .header("User-Agent", "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36")
        if (!referer.isNullOrBlank()) rb.header("Referer", referer)
        tvBoxPosterOkClient.newCall(rb.build()).execute().use { resp ->
            if (resp.isSuccessful) resp.body?.string() else null
        }
    }.getOrNull()

    fun normMatch(s: String): String = s.lowercase(Locale.ROOT).replace(Regex("[\\s\\p{P}·：:]+"), "")
    val coreNorm = normMatch(baseNoSeason.ifBlank { clean })
    fun titleMatches(candidateTitle: String): Boolean {
        val cNorm = normMatch(candidateTitle)
        if (cNorm.isEmpty() || coreNorm.isEmpty()) return false
        return cNorm.contains(coreNorm) || (cNorm.length >= 2 && coreNorm.contains(cNorm))
    }

    // 1. 优先全量尝试豆瓣影视建议（先精确季名，再主片名，避免被其他渠道错配）
    for (q in queries) {
        val enc = java.net.URLEncoder.encode(q, "UTF-8")
        val dbRaw = httpText("https://movie.douban.com/j/subject_suggest?q=$enc", "https://movie.douban.com/")
        if (!dbRaw.isNullOrBlank()) {
            val dbUrl = runCatching {
                val arr = org.json.JSONArray(dbRaw)
                (0 until arr.length()).firstNotNullOfOrNull { idx ->
                    val item = arr.optJSONObject(idx) ?: return@firstNotNullOfOrNull null
                    val itemTitle = item.optString("title")
                    if (!titleMatches(itemTitle)) return@firstNotNullOfOrNull null
                    item.optString("img").trim().takeIf { it.startsWith("http") }
                }
            }.getOrNull()
            if (!dbUrl.isNullOrBlank()) {
                tvBoxScrapedUrlCache[clean] = dbUrl
                return dbUrl
            }
        }
    }

    // 2. Bangumi 番剧/动漫库（严格校验片名匹配，防止返回无关动漫海报）
    for (q in queries) {
        val enc = java.net.URLEncoder.encode(q, "UTF-8")
        val bgmRaw = httpText("https://api.bgm.tv/search/subject/$enc?type=2&responseGroup=medium&max_results=8")
        if (!bgmRaw.isNullOrBlank()) {
            val bgmUrl = runCatching {
                val obj = org.json.JSONObject(bgmRaw)
                val list = obj.optJSONArray("list")
                if (list != null && list.length() > 0) {
                    (0 until list.length()).firstNotNullOfOrNull { idx ->
                        val subj = list.optJSONObject(idx) ?: return@firstNotNullOfOrNull null
                        val nCn = subj.optString("name_cn")
                        val nOrig = subj.optString("name")
                        if (!titleMatches(nCn) && !titleMatches(nOrig)) return@firstNotNullOfOrNull null
                        val imgs = subj.optJSONObject("images")
                        (imgs?.optString("large")?.takeIf { it.startsWith("http") }
                            ?: imgs?.optString("common")?.takeIf { it.startsWith("http") }
                            ?: imgs?.optString("medium")?.takeIf { it.startsWith("http") })
                    }
                } else null
            }.getOrNull()
            if (!bgmUrl.isNullOrBlank()) {
                tvBoxScrapedUrlCache[clean] = bgmUrl
                return bgmUrl
            }
        }
    }



    if (tvBoxScrapedUrlCache.size > 300) tvBoxScrapedUrlCache.clear()
    tvBoxScrapedUrlCache[clean] = ""
    return null
}

@Composable
private fun TvBoxPosterImage(
    url: String,
    contentDescription: String?,
    modifier: Modifier = Modifier
) {
    val cleanTitle = cleanPosterQueryTitle(contentDescription)
    val cacheKey = url.ifBlank { "title:$cleanTitle" }
    var bmp by remember(cacheKey, cleanTitle) {
        mutableStateOf(
            (if (cacheKey.isNotBlank()) tvBoxImageCache.get(cacheKey) else null)
                ?: (if (cleanTitle.isNotBlank()) tvBoxTitlePosterCache.get(cleanTitle) else null)
        )
    }
    LaunchedEffect(cacheKey, cleanTitle) {
        if (bmp == null) {
            val loaded = withContext(Dispatchers.IO) {
                tvBoxPosterFetchSem.withPermit {
                suspend fun fetchBmp(raw: String): android.graphics.Bitmap? {
                    var clean = raw.trim()
                    if (clean.isBlank()) return null
                    // 解析并剥离 TVBox 常见的 @Referer= / @User-Agent= / @Cookie= 后缀
                    val extraHeaders = mutableMapOf<String, String>()
                    val atIdx = clean.indexOf('@')
                    if (atIdx > 0 && clean.substring(atIdx).contains('=')) {
                        val suffix = clean.substring(atIdx + 1)
                        clean = clean.substring(0, atIdx).trim()
                        suffix.split('@').forEach { part ->
                            val kv = part.split('=', limit = 2)
                            if (kv.size == 2) {
                                val k = kv[0].trim()
                                val v = kv[1].trim()
                                if (k.isNotEmpty() && v.isNotEmpty()) extraHeaders[k] = v
                            }
                        }
                    }
                    if (clean.startsWith("//")) clean = "https:$clean"
                    if (!clean.startsWith("http://", true) && !clean.startsWith("https://", true)) return null
                    val tries = if (clean.startsWith("http://", ignoreCase = true)) {
                        listOf(clean, "https://" + clean.drop(7))
                    } else listOf(clean)
                    for (cand in tries) {
                        val b = runCatching {
                            val parsed = URL(cand)
                            val host = parsed.host.lowercase()
                            val defaultRef = if (host.contains("douban")) "https://movie.douban.com/" else "${parsed.protocol}://${parsed.host}/"
                            val rb = okhttp3.Request.Builder()
                                .url(cand)
                                .header("User-Agent", extraHeaders["User-Agent"] ?: "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36")
                                .header("Accept", "image/avif,image/webp,image/apng,image/*,*/*;q=0.8")
                                .header("Referer", extraHeaders["Referer"] ?: defaultRef)
                            extraHeaders["Cookie"]?.let { rb.header("Cookie", it) }
                            val bytes = executePosterCallBytes(rb.build()) ?: return@runCatching null
                            if (bytes.isEmpty() || bytes.size > 4 * 1024 * 1024) return@runCatching null
                            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
                            var sample = 1
                            while (bounds.outWidth / sample > 260 || bounds.outHeight / sample > 390) {
                                sample *= 2
                            }
                            val opts = BitmapFactory.Options().apply {
                                inSampleSize = sample
                                inPreferredConfig = Bitmap.Config.RGB_565
                            }
                            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
                        }.getOrNull()
                        if (b != null && b.width >= 16 && b.height >= 16) return b
                    }
                    return null
                }
                var img = fetchBmp(url)
                if (img == null && cleanTitle.isNotBlank()) {
                    img = tvBoxTitlePosterCache.get(cleanTitle)
                }
                if (img == null && !contentDescription.isNullOrBlank()) {
                    val scraped = scrapePosterUrlMultiChannel(contentDescription)
                    if (!scraped.isNullOrBlank()) {
                        img = fetchBmp(scraped)
                    }
                }
                img
                }
            }
            if (loaded != null) {
                if (cacheKey.isNotBlank()) tvBoxImageCache.put(cacheKey, loaded)
                if (cleanTitle.isNotBlank()) tvBoxTitlePosterCache.put(cleanTitle, loaded)
                bmp = loaded
            }
        }
    }

    val imgBmp = remember(bmp) { bmp?.takeIf { !it.isRecycled }?.asImageBitmap() }
    if (imgBmp != null) {
        Image(
            bitmap = imgBmp,
            contentDescription = contentDescription,
            contentScale = ContentScale.Crop,
            modifier = modifier
        )
    } else {
        Box(
            modifier = modifier.background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Movie,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
                modifier = Modifier.size(30.dp)
            )
        }
    }
}

@kotlin.OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun TvBoxScreen(
    downloadManager: BrowserDownloadManager? = null,
    onExitApp: () -> Unit = {}
) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val scope = rememberCoroutineScope()
    val repo = remember { TvBoxRepository(context) }
    val danmakuMgr = remember { TvBoxDanmakuManager(context) }
    val sharedExoPlayer = remember {
        val sslFactory = runCatching {
            val tm = arrayOf<javax.net.ssl.TrustManager>(object : javax.net.ssl.X509TrustManager {
                override fun checkClientTrusted(chain: Array<java.security.cert.X509Certificate>, authType: String) {}
                override fun checkServerTrusted(chain: Array<java.security.cert.X509Certificate>, authType: String) {}
                override fun getAcceptedIssuers(): Array<java.security.cert.X509Certificate> = emptyArray()
            })
            val sc = javax.net.ssl.SSLContext.getInstance("TLS")
            sc.init(null, tm, java.security.SecureRandom())
            sc.socketFactory
        }.getOrNull()
        val safeDns = object : okhttp3.Dns {
            private val cache = java.util.concurrent.ConcurrentHashMap<String, Pair<Long, List<java.net.InetAddress>>>()
            private val ttlMs = 10 * 60 * 1000L

            private fun isFakeIp(addr: java.net.InetAddress): Boolean {
                val bytes = addr.address
                if (bytes.size != 4) return false
                val b0 = bytes[0].toInt() and 0xFF
                val b1 = bytes[1].toInt() and 0xFF
                return b0 == 198 && (b1 == 18 || b1 == 19)
            }

            private fun isLocalOrIpHost(hostname: String): Boolean {
                val h = hostname.trim().lowercase()
                if (h == "localhost" || h.endsWith(".local") || h.endsWith(".lan") || h.endsWith(".home.arpa")) {
                    return true
                }
                // 纯 IPv4/IPv6 字面量直接交给系统解析
                if (h.contains(":") || h.all { it.isDigit() || it == '.' }) {
                    return true
                }
                return false
            }

            private fun queryDoh(baseUrl: String, hostname: String): List<java.net.InetAddress> {
                return runCatching {
                    val conn = java.net.URL("$baseUrl?name=${java.net.URLEncoder.encode(hostname, "UTF-8")}&type=A")
                        .openConnection() as java.net.HttpURLConnection
                    conn.connectTimeout = 2500
                    conn.readTimeout = 2500
                    conn.setRequestProperty("Accept", "application/dns-json")
                    val text = conn.inputStream.bufferedReader().readText()
                    val ans = org.json.JSONObject(text).optJSONArray("Answer") ?: return@runCatching emptyList()
                    buildList {
                        for (i in 0 until ans.length()) {
                            val obj = ans.optJSONObject(i) ?: continue
                            if (obj.optInt("type") == 1) {
                                val ip = obj.optString("data").trim()
                                if (ip.isNotBlank() && ip != "0.0.0.0" && ip != "127.0.0.1") {
                                    val addr = java.net.InetAddress.getByName(ip)
                                    if (!isFakeIp(addr) && !addr.isAnyLocalAddress && !addr.isLoopbackAddress) {
                                        add(addr)
                                    }
                                }
                            }
                        }
                    }
                }.getOrNull().orEmpty()
            }

            override fun lookup(hostname: String): List<java.net.InetAddress> {
                if (isLocalOrIpHost(hostname)) {
                    return okhttp3.Dns.SYSTEM.lookup(hostname)
                }
                val now = System.currentTimeMillis()
                cache[hostname]?.let { (ts, list) ->
                    if (now - ts < ttlMs && list.isNotEmpty()) return list
                }
                val sys = runCatching { okhttp3.Dns.SYSTEM.lookup(hostname) }.getOrNull().orEmpty()
                    .filter { !it.isAnyLocalAddress && !it.isLoopbackAddress }
                val hasFakeIp = sys.any { isFakeIp(it) }
                if (sys.isNotEmpty() && !hasFakeIp) {
                    return sys
                }
                // 软路由 Fake-IP (198.18.0.0/15) 或系统 DNS 失败时，直查国内 DoH 拿真实 CDN IP
                val dohList = queryDoh("https://223.5.5.5/resolve", hostname)
                    .ifEmpty { queryDoh("https://1.12.12.12/resolve", hostname) }
                if (dohList.isNotEmpty()) {
                    cache[hostname] = now to dohList
                    return dohList
                }
                if (sys.isNotEmpty()) return sys
                throw java.net.UnknownHostException("DNS blocked or unreachable: $hostname")
            }
        }
        val okClientBuilder = okhttp3.OkHttpClient.Builder()
            .dns(safeDns)
            .connectTimeout(8, java.util.concurrent.TimeUnit.SECONDS)
            .readTimeout(15, java.util.concurrent.TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .followRedirects(true)
            .followSslRedirects(true)
            .connectionPool(okhttp3.ConnectionPool(24, 120, java.util.concurrent.TimeUnit.SECONDS))
            .hostnameVerifier { _, _ -> true }
        if (sslFactory != null) {
            val tm = object : javax.net.ssl.X509TrustManager {
                override fun checkClientTrusted(chain: Array<java.security.cert.X509Certificate>, authType: String) {}
                override fun checkServerTrusted(chain: Array<java.security.cert.X509Certificate>, authType: String) {}
                override fun getAcceptedIssuers(): Array<java.security.cert.X509Certificate> = emptyArray()
            }
            okClientBuilder.sslSocketFactory(sslFactory, tm)
        }
        val okClient = okClientBuilder.build()
        val okHttp11Client = okClient.newBuilder()
            .protocols(listOf(okhttp3.Protocol.HTTP_1_1))
            .build()
        val ua = "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"
        val httpFactory = androidx.media3.datasource.DataSource.Factory {
            object : androidx.media3.datasource.BaseDataSource(true) {
                private var activeCall: okhttp3.Call? = null
                private var response: okhttp3.Response? = null
                private var stream: java.io.InputStream? = null
                private var openedUri: android.net.Uri? = null
                private var bytesRemaining: Long = 0L
                private var started: Boolean = false

                override fun open(dataSpec: androidx.media3.datasource.DataSpec): Long {
                    started = false
                    transferInitializing(dataSpec)
                    val urlStr = dataSpec.uri.toString()
                    val playHeaders = tvBoxActivePlayHeaders.get()
                    val lowerUrl = urlStr.lowercase(Locale.ROOT)
                    val hasExplicitCookie = dataSpec.httpRequestHeaders.keys.any { it.equals("Cookie", ignoreCase = true) } ||
                        playHeaders.keys.any { it.equals("Cookie", ignoreCase = true) }
                    val hasExplicitRef = dataSpec.httpRequestHeaders.keys.any { it.equals("Referer", ignoreCase = true) } ||
                        playHeaders.keys.any { it.equals("Referer", ignoreCase = true) }
                    val autoSiteRef = if (!hasExplicitRef && (lowerUrl.contains("bilivideo.com") || lowerUrl.contains("bilibili.com"))) {
                        "https://www.bilibili.com/"
                    } else null
                    val autoDriveCookie = if (!hasExplicitCookie) {
                        when {
                            lowerUrl.contains("quark.cn") -> TvBoxCloudDriveAuthManager.getCredential(context, CloudDriveType.QUARK)
                            lowerUrl.contains("uc.cn") -> TvBoxCloudDriveAuthManager.getCredential(context, CloudDriveType.UC)
                            lowerUrl.contains("baidupcs.com") || lowerUrl.contains("baidu.com") -> TvBoxCloudDriveAuthManager.getCredential(context, CloudDriveType.BAIDU)
                            else -> ""
                        }
                    } else ""
                    val autoDriveRef = if (!hasExplicitRef) {
                        when {
                            lowerUrl.contains("quark.cn") -> "https://pan.quark.cn/"
                            lowerUrl.contains("uc.cn") -> "https://drive.uc.cn/"
                            lowerUrl.contains("aliyundrive.com") || lowerUrl.contains("alipan.com") -> "https://www.aliyundrive.com/"
                            lowerUrl.contains("baidupcs.com") || lowerUrl.contains("baidu.com") -> "https://pan.baidu.com/"
                            else -> ""
                        }
                    } else ""
                    fun buildReq(customUa: String, addOriginReferer: Boolean): okhttp3.Request {
                        val rb = okhttp3.Request.Builder()
                            .url(urlStr)
                            .header("User-Agent", customUa)
                            .header("Accept", "*/*")
                            .header("Accept-Encoding", "identity")
                        if (autoDriveRef.isNotBlank()) {
                            rb.header("Referer", autoDriveRef)
                        } else if (addOriginReferer) {
                            runCatching {
                                val u = java.net.URL(urlStr)
                                val origin = "${u.protocol}://${u.authority}"
                                rb.header("Referer", "$origin/")
                                rb.header("Origin", origin)
                            }
                        }
                        if (!autoSiteRef.isNullOrBlank()) rb.header("Referer", autoSiteRef)
                        if (autoDriveCookie.isNotBlank()) {
                            rb.header("Cookie", autoDriveCookie)
                        }
                        playHeaders.forEach { (k, v) ->
                            rb.header(k, v)
                        }
                        dataSpec.httpRequestHeaders.forEach { (k, v) ->
                            rb.header(k, v)
                        }
                        if (dataSpec.position > 0L || dataSpec.length != androidx.media3.common.C.LENGTH_UNSET.toLong()) {
                            val end = if (dataSpec.length != androidx.media3.common.C.LENGTH_UNSET.toLong()) {
                                (dataSpec.position + dataSpec.length - 1).toString()
                            } else ""
                            rb.header("Range", "bytes=${dataSpec.position}-$end")
                        }
                        return rb.build()
                    }

                    val isCloudDriveCdn = lowerUrl.contains("quark.cn") ||
                        lowerUrl.contains("uc.cn") ||
                        lowerUrl.contains("aliyundrive.com") ||
                        lowerUrl.contains("alipan.com") ||
                        lowerUrl.contains("baidupcs.com") ||
                        lowerUrl.contains("baidu.com") ||
                        lowerUrl.contains("115cdn") ||
                        lowerUrl.contains("115.com") ||
                        lowerUrl.contains("123pan")
                    val primaryClient = if (isCloudDriveCdn) okHttp11Client else okClient
                    fun execCall(client: okhttp3.OkHttpClient, req: okhttp3.Request): okhttp3.Response {
                        val c = client.newCall(req)
                        activeCall = c
                        return c.execute()
                    }
                    var resp = execCall(primaryClient, buildReq(ua, addOriginReferer = false))
                    if ((resp.code == 403 || resp.code == 444) && !hasExplicitRef) {
                        resp.close()
                        resp = execCall(primaryClient, buildReq(ua, addOriginReferer = true))
                    }
                    if (resp.code == 403 || resp.code == 444 || resp.code == 404) {
                        resp.close()
                        resp = execCall(okHttp11Client, buildReq("okhttp/3.12.11", addOriginReferer = false))
                    }
                    if (resp.code == 403 || resp.code == 444) {
                        resp.close()
                        resp = execCall(okHttp11Client, buildReq("Lavf/58.76.100", addOriginReferer = false))
                    }
                    if (resp.code == 403 || resp.code == 444) {
                        resp.close()
                        resp = execCall(okHttp11Client, buildReq("Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36", addOriginReferer = !hasExplicitRef))
                    }
                    response = resp
                    if (!resp.isSuccessful) {
                        val code = resp.code
                        resp.close()
                        throw androidx.media3.datasource.HttpDataSource.InvalidResponseCodeException(
                            code,
                            resp.message,
                            null,
                            resp.headers.toMultimap(),
                            dataSpec,
                            ByteArray(0)
                        )
                    }
                    val body = resp.body ?: throw java.io.IOException("Empty body")
                    stream = body.byteStream()
                    openedUri = runCatching { android.net.Uri.parse(resp.request.url.toString()) }.getOrDefault(dataSpec.uri)
                    val contentLen = body.contentLength()
                    bytesRemaining = if (dataSpec.length != androidx.media3.common.C.LENGTH_UNSET.toLong()) {
                        dataSpec.length
                    } else if (contentLen >= 0L) {
                        contentLen
                    } else {
                        androidx.media3.common.C.LENGTH_UNSET.toLong()
                    }
                    transferStarted(dataSpec)
                    started = true
                    return bytesRemaining
                }

                override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
                    if (length == 0) return 0
                    if (bytesRemaining == 0L) return androidx.media3.common.C.RESULT_END_OF_INPUT
                    val toRead = if (bytesRemaining == androidx.media3.common.C.LENGTH_UNSET.toLong()) {
                        length
                    } else {
                        minOf(length.toLong(), bytesRemaining).toInt()
                    }
                    val n = stream?.read(buffer, offset, toRead) ?: -1
                    if (n == -1) return androidx.media3.common.C.RESULT_END_OF_INPUT
                    if (bytesRemaining != androidx.media3.common.C.LENGTH_UNSET.toLong()) {
                        bytesRemaining -= n
                    }
                    bytesTransferred(n)
                    return n
                }

                override fun getUri(): android.net.Uri? = openedUri

                override fun close() {
                    openedUri = null
                    // 立即 cancel 底层 Call，避免 20GB+ 大文件 seek/切段时 OkHttp 尝试排空连接导致数百毫秒卡顿
                    runCatching { activeCall?.cancel() }
                    activeCall = null
                    runCatching { stream?.close() }
                    runCatching { response?.close() }
                    stream = null
                    response = null
                    if (started) {
                        started = false
                        transferEnded()
                    }
                }
            }
        }
        val dataSourceFactory = DefaultDataSource.Factory(context, httpFactory)
        val extractorsFactory = DefaultExtractorsFactory()
            .setConstantBitrateSeekingEnabled(true)
        val fastRetryPolicy = object : androidx.media3.exoplayer.upstream.DefaultLoadErrorHandlingPolicy(4) {
            override fun getRetryDelayMsFor(loadErrorInfo: androidx.media3.exoplayer.upstream.LoadErrorHandlingPolicy.LoadErrorInfo): Long {
                return when (loadErrorInfo.errorCount) {
                    1 -> 600L
                    2 -> 1_200L
                    3 -> 2_200L
                    else -> 3_000L
                }
            }
        }
        val mediaSourceFactory = DefaultMediaSourceFactory(dataSourceFactory, extractorsFactory)
            .setLoadErrorHandlingPolicy(fastRetryPolicy)
        val loadControl = androidx.media3.exoplayer.DefaultLoadControl.Builder()
            .setAllocator(androidx.media3.exoplayer.upstream.DefaultAllocator(true, androidx.media3.common.C.DEFAULT_BUFFER_SEGMENT_SIZE))
            .setBufferDurationsMs(60_000, 120_000, 2_000, 8_000)
            .setTargetBufferBytes(80 * 1024 * 1024)
            .setBackBuffer(20_000, true)
            .setPrioritizeTimeOverSizeThresholds(true)
            .build()
        val audioAttrs = androidx.media3.common.AudioAttributes.Builder()
            .setUsage(androidx.media3.common.C.USAGE_MEDIA)
            .setContentType(androidx.media3.common.C.AUDIO_CONTENT_TYPE_MOVIE)
            .build()
        val swFlag = java.util.concurrent.atomic.AtomicBoolean(false)
        val renderersFactory = object : androidx.media3.exoplayer.DefaultRenderersFactory(context) {
            override fun buildAudioSink(
                context: android.content.Context,
                enableFloatOutput: Boolean,
                enableAudioTrackPlaybackParams: Boolean
            ): androidx.media3.exoplayer.audio.AudioSink {
                return androidx.media3.exoplayer.audio.DefaultAudioSink.Builder(context)
                    .setAudioCapabilities(androidx.media3.exoplayer.audio.AudioCapabilities.DEFAULT_AUDIO_CAPABILITIES)
                    .setEnableFloatOutput(enableFloatOutput)
                    .setEnableAudioTrackPlaybackParams(enableAudioTrackPlaybackParams)
                    .build()
            }
        }
            .setEnableDecoderFallback(true)
            .setMediaCodecSelector { mimeType, requiresSecureDecoder, requiresTunnelingDecoder ->
                val all = androidx.media3.exoplayer.mediacodec.MediaCodecSelector.DEFAULT.getDecoderInfos(
                    mimeType,
                    requiresSecureDecoder,
                    requiresTunnelingDecoder
                )
                if (swFlag.get() && mimeType.startsWith("video/", ignoreCase = true)) {
                    val sw = all.filter {
                        val n = it.name.lowercase()
                        it.softwareOnly || n.startsWith("c2.android.") || n.startsWith("omx.google.")
                    }
                    sw.ifEmpty { all }
                } else {
                    all
                }
            }
        ExoPlayer.Builder(context, renderersFactory)
            .setMediaSourceFactory(mediaSourceFactory)
            .setLoadControl(loadControl)
            .setWakeMode(androidx.media3.common.C.WAKE_MODE_NETWORK)
            .build()
            .apply {
                tvBoxSoftwareDecoderFlags[this] = swFlag
                setAudioAttributes(audioAttrs, true)
                trackSelectionParameters = trackSelectionParameters
                    .buildUpon()
                    .setMaxAudioChannelCount(2)
                    .setPreferredAudioMimeTypes(
                        androidx.media3.common.MimeTypes.AUDIO_AAC,
                        androidx.media3.common.MimeTypes.AUDIO_MPEG,
                        androidx.media3.common.MimeTypes.AUDIO_OPUS,
                        androidx.media3.common.MimeTypes.AUDIO_VORBIS
                    )
                    .build()
                playWhenReady = true
                setSeekParameters(SeekParameters.CLOSEST_SYNC)
            }
    }
    val localExoPlayer = remember {
        val baseFactory = DefaultDataSource.Factory(context)
        val skipOffsetCache = java.util.concurrent.ConcurrentHashMap<String, Long>()
        val dataSourceFactory = androidx.media3.datasource.DataSource.Factory {
            val inner = baseFactory.createDataSource()
            object : androidx.media3.datasource.DataSource {
                private var skipOffset = 0L
                override fun addTransferListener(transferListener: androidx.media3.datasource.TransferListener) {
                    inner.addTransferListener(transferListener)
                }
                override fun open(dataSpec: androidx.media3.datasource.DataSpec): Long {
                    val uriLower = dataSpec.uri.toString().lowercase()
                    val isDirectContainer = uriLower.endsWith(".mp4") || uriLower.endsWith(".mkv") ||
                        uriLower.endsWith(".mov") || uriLower.endsWith(".m4v") ||
                        uriLower.endsWith(".webm") || uriLower.endsWith(".flv")
                    if (isDirectContainer) {
                        return inner.open(dataSpec)
                    }
                    if (dataSpec.position == 0L) {
                        val quickLen = 512
                        val quickBuf = ByteArray(quickLen)
                        var qRead = 0
                        runCatching {
                            inner.open(dataSpec.buildUpon().setLength(quickLen.toLong()).build())
                            while (qRead < quickLen) {
                                val r = inner.read(quickBuf, qRead, quickLen - qRead)
                                if (r <= 0) break
                                qRead += r
                            }
                        }
                        runCatching { inner.close() }
                        val isKnownClean = (qRead > 376 && quickBuf[0] == 0x47.toByte() && quickBuf[188] == 0x47.toByte() && quickBuf[376] == 0x47.toByte()) ||
                            (qRead >= 8 && quickBuf[4] == 'f'.code.toByte() && quickBuf[5] == 't'.code.toByte()) ||
                            (qRead >= 3 && quickBuf[0] == 'F'.code.toByte() && quickBuf[1] == 'L'.code.toByte() && quickBuf[2] == 'V'.code.toByte()) ||
                            (qRead >= 4 && quickBuf[0] == 0x1A.toByte() && quickBuf[1] == 0x45.toByte())
                        var foundSync = 0
                        if (!isKnownClean && qRead > 0) {
                            val probeLen = 524288
                            val probeBuf = ByteArray(probeLen)
                            var readTotal = 0
                            runCatching {
                                inner.open(dataSpec.buildUpon().setLength(probeLen.toLong()).build())
                                while (readTotal < probeLen) {
                                    val r = inner.read(probeBuf, readTotal, probeLen - readTotal)
                                    if (r <= 0) break
                                    readTotal += r
                                }
                            }
                            runCatching { inner.close() }
                            if (readTotal > 376) {
                                for (idx in 0 until (readTotal - 376)) {
                                    if (probeBuf[idx] == 0x47.toByte() &&
                                        probeBuf[idx + 188] == 0x47.toByte() &&
                                        probeBuf[idx + 376] == 0x47.toByte() &&
                                        (idx + 564 >= readTotal || probeBuf[idx + 564] == 0x47.toByte())
                                    ) {
                                        foundSync = idx
                                        break
                                    }
                                }
                            }
                        }
                        skipOffset = foundSync.toLong()
                        skipOffsetCache[dataSpec.uri.toString()] = skipOffset
                        val realSpec = if (skipOffset > 0L) {
                            dataSpec.buildUpon().setPosition(skipOffset).build()
                        } else dataSpec
                        return inner.open(realSpec)
                    }
                    val effectiveOffset = if (skipOffset > 0L) skipOffset else (skipOffsetCache[dataSpec.uri.toString()] ?: 0L)
                    val adjSpec = if (effectiveOffset > 0L) {
                        dataSpec.buildUpon().setPosition(dataSpec.position + effectiveOffset).build()
                    } else dataSpec
                    return inner.open(adjSpec)
                }
                override fun read(buffer: ByteArray, offset: Int, length: Int): Int = inner.read(buffer, offset, length)
                override fun getUri(): android.net.Uri? = inner.uri
                override fun getResponseHeaders(): Map<String, List<String>> = inner.responseHeaders
                override fun close() = inner.close()
            }
        }
        val extractorsFactory = DefaultExtractorsFactory()
            .setConstantBitrateSeekingEnabled(true)
            .setTsExtractorFlags(
                androidx.media3.extractor.ts.DefaultTsPayloadReaderFactory.FLAG_ALLOW_NON_IDR_KEYFRAMES
            )
        val mediaSourceFactory = DefaultMediaSourceFactory(dataSourceFactory, extractorsFactory)
        val localLoadControl = androidx.media3.exoplayer.DefaultLoadControl.Builder()
            .setBufferDurationsMs(2_000, 15_000, 300, 800)
            .setPrioritizeTimeOverSizeThresholds(true)
            .build()
        val audioAttrs = androidx.media3.common.AudioAttributes.Builder()
            .setUsage(androidx.media3.common.C.USAGE_MEDIA)
            .setContentType(androidx.media3.common.C.AUDIO_CONTENT_TYPE_MOVIE)
            .build()
        val swFlag = java.util.concurrent.atomic.AtomicBoolean(false)
        val renderersFactory = object : androidx.media3.exoplayer.DefaultRenderersFactory(context) {
            override fun buildAudioSink(
                context: android.content.Context,
                enableFloatOutput: Boolean,
                enableAudioTrackPlaybackParams: Boolean
            ): androidx.media3.exoplayer.audio.AudioSink {
                return androidx.media3.exoplayer.audio.DefaultAudioSink.Builder(context)
                    .setAudioCapabilities(androidx.media3.exoplayer.audio.AudioCapabilities.DEFAULT_AUDIO_CAPABILITIES)
                    .setEnableFloatOutput(enableFloatOutput)
                    .setEnableAudioTrackPlaybackParams(enableAudioTrackPlaybackParams)
                    .build()
            }
        }
            .setEnableDecoderFallback(true)
            .setMediaCodecSelector { mimeType, requiresSecureDecoder, requiresTunnelingDecoder ->
                val all = androidx.media3.exoplayer.mediacodec.MediaCodecSelector.DEFAULT.getDecoderInfos(
                    mimeType,
                    requiresSecureDecoder,
                    requiresTunnelingDecoder
                )
                if (swFlag.get() && mimeType.startsWith("video/", ignoreCase = true)) {
                    val sw = all.filter {
                        val n = it.name.lowercase()
                        it.softwareOnly || n.startsWith("c2.android.") || n.startsWith("omx.google.")
                    }
                    sw.ifEmpty { all }
                } else {
                    all
                }
            }
        ExoPlayer.Builder(context, renderersFactory)
            .setMediaSourceFactory(mediaSourceFactory)
            .setLoadControl(localLoadControl)
            .build()
            .apply {
                tvBoxSoftwareDecoderFlags[this] = swFlag
                setAudioAttributes(audioAttrs, true)
                trackSelectionParameters = trackSelectionParameters
                    .buildUpon()
                    .setMaxAudioChannelCount(2)
                    .setPreferredAudioMimeTypes(
                        androidx.media3.common.MimeTypes.AUDIO_AAC,
                        androidx.media3.common.MimeTypes.AUDIO_MPEG,
                        androidx.media3.common.MimeTypes.AUDIO_OPUS,
                        androidx.media3.common.MimeTypes.AUDIO_VORBIS
                    )
                    .build()
                playWhenReady = true
                setSeekParameters(SeekParameters.CLOSEST_SYNC)
            }
    }

    var userPaused by remember { mutableStateOf(false) }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, sharedExoPlayer) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE || event == Lifecycle.Event.ON_STOP) {
                userPaused = true
                sharedExoPlayer.playWhenReady = false
                sharedExoPlayer.pause()
                localExoPlayer.playWhenReady = false
                localExoPlayer.pause()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }
    DisposableEffect(Unit) {
        onDispose {
            sharedExoPlayer.release()
            localExoPlayer.release()
        }
    }
    val dm = remember(downloadManager, context) {
        downloadManager ?: BrowserDownloadManager(context, ProxyManager(context, GfwRuleManager(context)))
    }
    val allDownloadItems by dm.items.collectAsState()
    var homeTab by remember { mutableIntStateOf(0) } // 0 = 影视库, 1 = 已下载
    var showEpisodeDownloadDialog by remember { mutableStateOf(false) }
    var showDownloadNoticeDialog by remember { mutableStateOf(false) }
    fun openEpisodeDownload() {
        if (TvBoxDownloadNoticePrefs.shouldShow(context)) {
            sharedExoPlayer.pause()
            localExoPlayer.pause()
            showDownloadNoticeDialog = true
        } else {
            showEpisodeDownloadDialog = true
        }
    }

    var subscriptions by remember { mutableStateOf(repo.getSubscriptions()) }
    var activeSubId by remember { mutableStateOf(repo.getActiveSubscriptionId()) }
    var parsedConfig by remember { mutableStateOf<TvBoxParsedConfig?>(repo.getCachedConfig(activeSubId)) }
    val knownSitesByKey = remember { mutableStateMapOf<String, TvBoxSite>() }
    val knownSitesByApi = remember { mutableStateMapOf<String, TvBoxSite>() }
    var activeRepoEntry by remember { mutableStateOf<TvBoxRepoEntry?>(null) }
    var isLoadingConfig by remember { mutableStateOf(false) }
    var configError by remember { mutableStateOf<String?>(null) }

    val initialCachedWall = remember { repo.getCachedHomeWall() }
    var activeSite by remember { mutableStateOf<TvBoxSite?>(null) }
    var categories by remember { mutableStateOf(initialCachedWall?.categories.orEmpty()) }
    var selectedCategoryId by remember { mutableStateOf(initialCachedWall?.selectedCategoryId.orEmpty()) }
    val orderedCategories = remember(categories, selectedCategoryId) {
        if (selectedCategoryId.isBlank()) categories
        else {
            val sel = categories.firstOrNull { it.typeId == selectedCategoryId }
            if (sel == null) categories else listOf(sel) + categories.filterNot { it.typeId == selectedCategoryId }
        }
    }
    var vodItems by remember { mutableStateOf(initialCachedWall?.items.orEmpty()) }
    var isLoadingVod by remember { mutableStateOf(false) }
    var wallRefreshTriggeredToday by remember { mutableStateOf(false) }
    var activeProbeJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    var vodMessage by remember { mutableStateOf<String?>(null) }
    var currentPage by remember { mutableIntStateOf(1) }

    var searchQuery by remember { mutableStateOf("") }
    var isSearching by remember { mutableStateOf(false) }
    var isProbingMetrics by remember { mutableStateOf(false) }
    var isShowingSearchResults by remember { mutableStateOf(false) }
    var tvSearchHistory by remember { mutableStateOf(repo.getSearchHistory()) }
    var showTvSearchHistory by remember { mutableStateOf(false) }
    val isImeVisible = WindowInsets.ime.getBottom(androidx.compose.ui.platform.LocalDensity.current) > 0
    var prevImeVisible by remember { mutableStateOf(false) }
    var isTvSearchFocused by remember { mutableStateOf(false) }
    var tvHistoryExpanded by remember { mutableStateOf(false) }
    LaunchedEffect(isImeVisible) {
        if (isImeVisible && !prevImeVisible) {
            if (isTvSearchFocused && tvSearchHistory.isNotEmpty()) {
                showTvSearchHistory = true
                tvHistoryExpanded = false
            }
        } else if (!isImeVisible && prevImeVisible) {
            showTvSearchHistory = false
            tvHistoryExpanded = false
            if (isTvSearchFocused) {
                runCatching { focusManager.clearFocus() }
            }
        }
        prevImeVisible = isImeVisible
    }
    var searchResultItems by remember { mutableStateOf<List<VodItem>>(emptyList()) }
    var showSearchLogDialog by remember { mutableStateOf(false) }
    var searchLogText by remember { mutableStateOf("") }
    var activeSearchKeyword by remember { mutableStateOf("") }
    val searchGridState = remember(activeSearchKeyword) { LazyGridState() }
    var searchSelectedSiteKey by remember(activeSearchKeyword) { mutableStateOf("") }

    var selectedDetail by remember { mutableStateOf<VodDetail?>(null) }
    LaunchedEffect(selectedDetail != null) {
        OpenListThumbThrottle.isVideoPlaybackActive = selectedDetail != null
    }
    var isLoadingDetail by remember { mutableStateOf(false) }
    var loadingDetailItemKey by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(isLoadingDetail) {
        if (!isLoadingDetail) loadingDetailItemKey = null
    }
    var detailLoadToken by remember { mutableLongStateOf(0L) }
    var browserFallbackItem by remember { mutableStateOf<VodItem?>(null) }

    var currentLineIndex by remember { mutableIntStateOf(0) }
    var currentEpisodeIndex by remember { mutableIntStateOf(0) }
    var failoverJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    var activePlaybackToken by remember { mutableLongStateOf(0L) }
    val triedLineIndices = remember { mutableSetOf<Int>() }
    val triedSiteKeys = remember { mutableSetOf<String>() }
    val triedSubIds = remember { mutableSetOf<String>() }
    var showFullscreenSourcePicker by remember { mutableStateOf(false) }
    var showFullscreenEpisodePicker by remember { mutableStateOf(false) }
    var fullscreenSourceCandidates by remember { mutableStateOf<List<VodItem>>(emptyList()) }
    var isLoadingFullscreenSources by remember { mutableStateOf(false) }
    var resolvedStreamUrl by remember { mutableStateOf("") }
    var useNativeForUrl by remember(resolvedStreamUrl) { mutableStateOf(false) }
    val activeExoPlayer = if (
        resolvedStreamUrl.startsWith("file://", ignoreCase = true) ||
        resolvedStreamUrl.startsWith("content://", ignoreCase = true)
    ) localExoPlayer else sharedExoPlayer
    var sniffingWebUrl by remember { mutableStateOf<String?>(null) }
    var isProbingStream by remember { mutableStateOf(false) }
    var initialSeekMs by remember { mutableLongStateOf(0L) }
    var justClearedEpKey by remember { mutableStateOf("") }
    var isFullscreen by remember { mutableStateOf(false) }
    var isSearchPage by remember { mutableStateOf(false) }
    var playerPrefs by remember { mutableStateOf(TvBoxPlayerPreferences.load(context)) }
    LaunchedEffect(selectedDetail?.item?.vodName) {
        playerPrefs = TvBoxPlayerPreferences.loadForShow(context, selectedDetail?.item?.vodName.orEmpty())
    }
    var showSkipSettingsDialog by remember { mutableStateOf(false) }
    var showAppSettingsDialog by remember { mutableStateOf(false) }
    var pendingUpdateInfo by remember { mutableStateOf<UpdateCheckResult.UpdateAvailable?>(null) }
    var pendingRestoreFocus by remember { mutableStateOf<FocusRequester?>(null) }
    val searchTabBtnFocus = remember { FocusRequester() }
    val sourceConfigBtnFocus = remember { FocusRequester() }
    val appSettingsBtnFocus = remember { FocusRequester() }
    val organizeBtnFocus = remember { FocusRequester() }
    val topQrCardFocus = remember { FocusRequester() }
    val openListBtnFocus = remember { FocusRequester() }
    val openListHubFirstFocus = remember { FocusRequester() }
    var isOpenListPage by remember { mutableStateOf(false) }
    var openListCreds by remember { mutableStateOf(com.jaben.jtv.data.OpenListClient.loadCredentials(context)) }
    var openListAutoLoginTrigger by remember { mutableIntStateOf(0) }
    var openListPageMode by remember { mutableStateOf("hub") }
    var openListCurrentPath by remember { mutableStateOf("/") }
    var openListLastAccountId by remember { mutableStateOf(openListCreds.id) }
    var openListFocusedPathMap by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    val doubanCategories = remember {
        listOf(
            VodCategory("all", "综合"),
            VodCategory("tv", "连续剧"),
            VodCategory("movie", "电影"),
            VodCategory("show", "综艺"),
            VodCategory("us", "美剧"),
            VodCategory("us_show", "美综"),
            VodCategory("jp", "日剧"),
            VodCategory("jp_show", "日综"),
            VodCategory("kr", "韩剧"),
            VodCategory("kr_show", "韩综"),
            VodCategory("th", "泰剧"),
            VodCategory("th_show", "泰综")
        )
    }
    var doubanCategoryId by remember { mutableStateOf("all") }
    val catFocusRequesters = remember { mutableStateMapOf<String, FocusRequester>() }
    val catRowState = rememberLazyListState()
    val focusCategoryButton: (String) -> Unit = { targetTypeId ->
        val targetIdx = doubanCategories.indexOfFirst { it.typeId == targetTypeId }.coerceAtLeast(0)
        val isVis = catRowState.layoutInfo.visibleItemsInfo.any { it.index == targetIdx }
        if (isVis) {
            runCatching { catFocusRequesters[targetTypeId]?.requestFocus() }
        } else {
            scope.launch {
                catRowState.animateScrollToItem(targetIdx)
                kotlinx.coroutines.delay(30L)
                runCatching { catFocusRequesters[targetTypeId]?.requestFocus() }
            }
        }
    }

    LaunchedEffect(Unit) {
        val res = runCatching {
            AppUpdateChecker.checkLatestRelease(context, respectIgnored = true)
        }.getOrNull()
        if (res is UpdateCheckResult.UpdateAvailable) {
            pendingUpdateInfo = res
        }
    }
    val lastFocusedHomeVodKeyRef = remember { arrayOfNulls<String>(1) }
    val lastFocusedSearchVodKeyRef = remember { arrayOfNulls<String>(1) }
    val homePosterKeyFocusRequesters = remember { mutableStateMapOf<String, FocusRequester>() }
    var returningFromDetail by remember { mutableStateOf(false) }
    var lastBackPressMs by remember { mutableLongStateOf(0L) }
    val lanUrl by LanPushServer.serverUrl.collectAsState()



    // 弹幕状态
    var danmakuSources by remember { mutableStateOf(danmakuMgr.getSources()) }
    var activeDanmakuSourceId by remember { mutableStateOf(danmakuMgr.getActiveSourceId()) }
    val subtitleMgr = remember { com.jaben.jtv.data.TvBoxSubtitleManager(context) }
    var subtitleSettings by remember { mutableStateOf(subtitleMgr.getSettings()) }
    var subtitleCues by remember { mutableStateOf<List<com.jaben.jtv.data.SubtitleCue>>(emptyList()) }
    var currentSubtitleName by remember { mutableStateOf("") }
    var showSubtitleSearchDialog by remember { mutableStateOf(false) }
    var showSubtitleSettingsDialog by remember { mutableStateOf(false) }
    var showSubtitleCuePickerDialog by remember { mutableStateOf(false) }
    var danmakuSettings by remember { mutableStateOf(danmakuMgr.getSettings()) }
    var danmakuComments by remember { mutableStateOf<List<DanmakuComment>>(emptyList()) }
    var danmakuCacheVersion by remember { mutableIntStateOf(0) }
    var danmakuLabel by remember { mutableStateOf("") }
    var isLoadingDanmaku by remember { mutableStateOf(false) }

    // 弹窗状态
    var showSettingsDialog by remember { mutableStateOf(false) }
    var showOrganizeDialog by remember { mutableStateOf(false) }
    val organizeState by TvBoxRepository.organizeState.collectAsState()
    var showCloudDriveFallbackDialog by remember { mutableStateOf(false) }
    var tvSearchThreads by remember { mutableIntStateOf(repo.getSearchThreads()) }
    var tvDownloadThreads by remember { mutableIntStateOf(repo.getDownloadThreads()) }
    var tvShowInGallery by remember { mutableStateOf(repo.getShowDownloadedInGallery()) }
    var blockAdultContent by remember { mutableStateOf(repo.getBlockAdultContent()) }
    var settingsDialogSourceDirty by remember { mutableStateOf(false) }
    var showHistoryDialog by remember { mutableStateOf(false) }
    var showDownloadsDialog by remember { mutableStateOf(false) }
    var showDanmakuSearchDialog by remember { mutableStateOf(false) }
    var showDanmakuStyleDialog by remember { mutableStateOf(false) }
    var wasPlayingBeforeDanmakuModal by remember { mutableStateOf(false) }

    val anyDanmakuModalOpen = showDanmakuSearchDialog || showDanmakuStyleDialog || showSubtitleSearchDialog || showSubtitleSettingsDialog || showSkipSettingsDialog || showDownloadsDialog || showEpisodeDownloadDialog
    LaunchedEffect(anyDanmakuModalOpen) {
        if (anyDanmakuModalOpen) {
            if (selectedDetail != null && !wasPlayingBeforeDanmakuModal) {
                wasPlayingBeforeDanmakuModal = !userPaused
            }
            if (selectedDetail != null) {
                userPaused = true
            }
        } else if (wasPlayingBeforeDanmakuModal) {
            wasPlayingBeforeDanmakuModal = false
            if (selectedDetail != null) {
                userPaused = false
            }
        }
    }
    var watchHistory by remember { mutableStateOf(repo.getWatchHistory()) }
    LaunchedEffect(selectedDetail) {
        if (selectedDetail == null) {
            watchHistory = repo.getWatchHistory()
        }
    }
    // 自动刮削缺少封面的历史记录（尤其是 OpenList 网盘影片）并持久化保存
    val missingPicKeys = remember(watchHistory) {
        watchHistory.filter { it.vodPic.isBlank() }.map { "${it.siteKey}|${it.vodId}|${it.vodName}" }.joinToString(",")
    }
    LaunchedEffect(missingPicKeys) {
        if (missingPicKeys.isBlank()) return@LaunchedEffect
        val targets = watchHistory.filter { it.vodPic.isBlank() }.take(20)
        targets.forEach { h ->
            // OpenList 历史记录优先使用所在文件夹刮削的剧集封面（竖版海报辨识度更高且与文件夹封面一致）
            val queryName = if (h.siteKey == "__openlist__") {
                val parentDirs = h.vodId.split('/').dropLast(1).map { it.trim() }.filter { it.isNotBlank() }
                val seasonLike = Regex("""^(?:s\d{1,2}|season\s*\d{1,2}|第[一二三四五六七八九十\d]+[季部])$""", RegexOption.IGNORE_CASE)
                parentDirs.lastOrNull { !seasonLike.matches(it) } ?: h.vodName
            } else {
                h.vodName
            }
            val scraped = OpenListPosterScraper.scrapePoster(context, queryName, h.vodId)
            if (!scraped.isNullOrBlank()) {
                val updated = repo.updateWatchHistoryPic(h.siteKey, h.vodId, scraped)
                watchHistory = updated
            }
        }
    }
    var pendingDeleteHistoryItem by remember { mutableStateOf<TvBoxWatchHistory?>(null) }
    var pendingDeleteHistoryIndex by remember { mutableIntStateOf(-1) }
    var pendingPostDeleteHistoryFocusIdx by remember { mutableIntStateOf(-1) }

    fun triggerDailyWallBackgroundRefreshIfNeeded() {
        if (wallRefreshTriggeredToday) return
        val cached = repo.getCachedHomeWall()
        val today = repo.todayDateString()
        if (cached != null && cached.lastRefreshDate == today) {
            wallRefreshTriggeredToday = true
            return
        }
        val targetSite = activeSite ?: return
        val targetCatId = selectedCategoryId
        wallRefreshTriggeredToday = true
        scope.launch {
            if (targetSite.isAnySupported) {
                val res = runCatching {
                    if (targetCatId.isNotBlank() && cached?.isDoubanFallback != true) {
                        val pageItems = repo.fetchCategoryPage(targetSite, targetCatId, 1)
                        categories to pageItems
                    } else {
                        repo.fetchHomeAndCategories(targetSite, fastTimeout = false)
                    }
                }.getOrNull()
                if (res != null && res.second.isNotEmpty()) {
                    val (cats, items) = res
                    val finalCats = if (cats.isNotEmpty()) cats else categories
                    repo.saveCachedHomeWall(targetSite, targetCatId, finalCats, items, isDoubanFallback = false, refreshDate = today)
                    if (activeSite?.key == targetSite.key) {
                        categories = finalCats
                        vodItems = items
                        vodMessage = null
                    }
                }
            } else {
                val doubanType = targetCatId.ifBlank { "tv" }
                val hot = runCatching { repo.fetchDoubanHot(doubanType) }.getOrDefault(emptyList())
                if (hot.isNotEmpty()) {
                    val finalCats = listOf(VodCategory("tv", "热门剧集"), VodCategory("movie", "热门电影"))
                    repo.saveCachedHomeWall(targetSite, doubanType, finalCats, hot, isDoubanFallback = true, refreshDate = today)
                    if (activeSite?.key == targetSite.key) {
                        categories = finalCats
                        vodItems = hot
                        vodMessage = null
                    }
                }
            }
        }
    }

    fun selectAndLoadSite(site: TvBoxSite?) {
        activeSite = site
        if (site == null) return
        repo.saveActiveSiteKey(site.key)
        val rememberedCatId = repo.getSavedSiteCategoryId(site.key)
        selectedCategoryId = rememberedCatId
        currentPage = 1
        scope.launch {
            isLoadingVod = true
            vodMessage = null
            if (site.isAnySupported) {
                val res = runCatching { repo.fetchHomeAndCategories(site) }
                if (res.isSuccess) {
                    val (cats, homeItems) = res.getOrThrow()
                    categories = cats
                    val validRemembered = rememberedCatId.isNotBlank() && cats.any { it.typeId == rememberedCatId }
                    val finalCatId = if (validRemembered) rememberedCatId else ""
                    selectedCategoryId = finalCatId
                    val finalItems = if (validRemembered) {
                        runCatching { repo.fetchCategoryPage(site, finalCatId, 1) }.getOrDefault(emptyList()).ifEmpty { homeItems }
                    } else {
                        homeItems
                    }
                    vodItems = finalItems
                    if (finalItems.isEmpty()) {
                        vodMessage = "该站点暂无返回影片，可尝试搜索或切换站点"
                    } else {
                        repo.saveCachedHomeWall(site, finalCatId, cats, finalItems, isDoubanFallback = false)
                    }
                } else {
                    val doubanCat = if (rememberedCatId == "movie" || rememberedCatId == "tv") rememberedCatId else "tv"
                    val hot = runCatching { repo.fetchDoubanHot(doubanCat) }.getOrDefault(emptyList())
                    if (hot.isNotEmpty()) {
                        val fallbackCats = listOf(VodCategory("tv", "热门剧集"), VodCategory("movie", "热门电影"))
                        categories = fallbackCats
                        selectedCategoryId = doubanCat
                        vodItems = hot
                        vodMessage = null
                        repo.saveCachedHomeWall(site, doubanCat, fallbackCats, hot, isDoubanFallback = true)
                    } else {
                        categories = emptyList()
                        vodItems = emptyList()
                        vodMessage = res.exceptionOrNull()?.message ?: "加载站点失败"
                    }
                }
            } else {
                // 插件扩展源（如饭太硬内的 csp_*）：展示豆瓣热门片单，点击即可跨站搜索播放
                val fallbackCats = listOf(VodCategory("tv", "热门剧集"), VodCategory("movie", "热门电影"))
                val doubanCat = if (rememberedCatId == "movie" || rememberedCatId == "tv") rememberedCatId else "tv"
                categories = fallbackCats
                selectedCategoryId = doubanCat
                val hot = repo.fetchDoubanHot(doubanCat)
                vodItems = hot
                vodMessage = null
                if (hot.isNotEmpty()) {
                    repo.saveCachedHomeWall(site, doubanCat, fallbackCats, hot, isDoubanFallback = true)
                }
            }
            isLoadingVod = false
        }
    }

    var prewarmPluginJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    fun applyLoadedConfig(cfg: TvBoxParsedConfig, preferFirstSite: Boolean = false) {
        parsedConfig = cfg
        prewarmPluginJob?.cancel()
        // 插件改为按需懒加载，避免刚打开软件时下载/初始化 spider.jar 导致卡顿和第三方弹窗
        cfg.sites.forEach { knownSitesByKey[it.key] = it; knownSitesByApi[it.effectiveApi] = it }
        val savedKey = if (preferFirstSite) "" else repo.getSavedActiveSiteKey()
        val doubanDefault = cfg.sites.firstOrNull { it.name.contains("豆瓣 | 搜索·插件") }
            ?: cfg.sites.firstOrNull { it.name.contains("豆瓣") }
        val savedSite = if (savedKey.isNotEmpty()) cfg.sites.firstOrNull { it.key == savedKey } else doubanDefault
        val preferred = savedSite ?: cfg.sites.firstOrNull()
        val orderedHttpSites = cfg.sites.filter { it.isHttpDirectSupported }
        if (orderedHttpSites.isEmpty() && savedSite == null) {
            selectAndLoadSite(preferred)
            return
        }
        val cachedWall = repo.getCachedHomeWall()
        if (!preferFirstSite && savedSite != null && cachedWall != null &&
            cachedWall.siteKey == savedSite.key && cachedWall.items.isNotEmpty()
        ) {
            activeProbeJob?.cancel()
            activeSite = savedSite
            repo.saveActiveSiteKey(savedSite.key)
            categories = cachedWall.categories
            selectedCategoryId = cachedWall.selectedCategoryId
            vodItems = cachedWall.items
            vodMessage = null
            isLoadingVod = false
            return
        }
        if (!preferFirstSite && savedSite != null && activeSite?.key == savedSite.key && vodItems.isNotEmpty()) {
            isLoadingVod = false
            return
        }
        activeSite = savedSite ?: orderedHttpSites.firstOrNull() ?: preferred
        selectedCategoryId = ""
        currentPage = 1
        activeProbeJob?.cancel()
        activeProbeJob = scope.launch {
            isLoadingVod = true
            vodMessage = null
            var matched = false

            // 1. 优先尝试上次选中的站点；若加载成功则保留为默认，否则再从第一个站点开始探测
            if (savedSite != null) {
                val rememberedCatId = repo.getSavedSiteCategoryId(savedSite.key)
                if (savedSite.isAnySupported) {
                    val savedRes = runCatching { repo.fetchHomeAndCategories(savedSite, fastTimeout = false) }.getOrNull()
                    if (savedRes != null && savedRes.second.isNotEmpty()) {
                        activeSite = savedSite
                        repo.saveActiveSiteKey(savedSite.key)
                        categories = savedRes.first
                        val validRemembered = rememberedCatId.isNotBlank() && savedRes.first.any { it.typeId == rememberedCatId }
                        val finalCatId = if (validRemembered) rememberedCatId else ""
                        selectedCategoryId = finalCatId
                        val finalItems = if (validRemembered) {
                            runCatching { repo.fetchCategoryPage(savedSite, finalCatId, 1) }.getOrDefault(emptyList()).ifEmpty { savedRes.second }
                        } else {
                            savedRes.second
                        }
                        vodItems = finalItems
                        vodMessage = null
                        repo.saveCachedHomeWall(savedSite, finalCatId, savedRes.first, finalItems, isDoubanFallback = false)
                        matched = true
                    }
                } else {
                    val doubanCat = if (rememberedCatId == "movie" || rememberedCatId == "tv") rememberedCatId else "tv"
                    val hot = runCatching { repo.fetchDoubanHot(doubanCat) }.getOrDefault(emptyList())
                    if (hot.isNotEmpty()) {
                        val fallbackCats = listOf(VodCategory("tv", "热门剧集"), VodCategory("movie", "热门电影"))
                        activeSite = savedSite
                        repo.saveActiveSiteKey(savedSite.key)
                        categories = fallbackCats
                        selectedCategoryId = doubanCat
                        vodItems = hot
                        vodMessage = null
                        repo.saveCachedHomeWall(savedSite, doubanCat, fallbackCats, hot, isDoubanFallback = true)
                        matched = true
                    }
                }
            }

            // 2. 若未命中（首次进入或上次选中的站点加载失败），从第一个可直连站点开始按顺序探测
            if (!matched) {
                val fallbackCandidates = orderedHttpSites.filter { it.key != savedSite?.key }
                for (batch in fallbackCandidates.chunked(6)) {
                    val results = coroutineScope {
                        batch.map { candidate ->
                            async {
                                candidate to runCatching { repo.fetchHomeAndCategories(candidate, fastTimeout = true) }.getOrNull()
                            }
                        }.awaitAll()
                    }
                    val hit = results.firstOrNull { (_, pair) -> pair != null && pair.second.isNotEmpty() }
                    if (hit != null) {
                        val (winner, pair) = hit
                        val (cats, items) = pair!!
                        activeSite = winner
                        repo.saveActiveSiteKey(winner.key)
                        categories = cats
                        vodItems = items
                        vodMessage = null
                        repo.saveCachedHomeWall(winner, "", cats, items, isDoubanFallback = false)
                        matched = true
                        break
                    }
                }
            }

            if (!matched && repo.getEnableJarSpider()) {
                val pluginCandidates = cfg.sites.filter { !it.isHttpDirectSupported && it.isAnySupported }.take(3)
                for (candidate in pluginCandidates) {
                    val pair = runCatching { repo.fetchHomeAndCategories(candidate, fastTimeout = true) }.getOrNull()
                    if (pair != null && (pair.first.isNotEmpty() || pair.second.isNotEmpty())) {
                        activeSite = candidate
                        repo.saveActiveSiteKey(candidate.key)
                        categories = pair.first
                        vodItems = pair.second
                        vodMessage = null
                        matched = true
                        break
                    }
                }
            }
            if (!matched) {
                val fallback = preferred ?: cfg.sites.firstOrNull()
                if (fallback != null && !fallback.isHttpDirectSupported) {
                    activeSite = fallback
                    repo.saveActiveSiteKey(fallback.key)
                    categories = listOf(VodCategory("tv", "热门剧集"), VodCategory("movie", "热门电影"))
                    selectedCategoryId = "tv"
                    vodItems = repo.fetchDoubanHot("tv")
                    vodMessage = null
                } else {
                    categories = emptyList()
                    vodItems = emptyList()
                    vodMessage = "该站点暂无返回影片，可尝试搜索或切换站点"
                }
            }
            isLoadingVod = false
        }
    }

    fun loadSubscription(sub: TvBoxSubscription, subRepo: TvBoxRepoEntry? = null, preferFirstSite: Boolean = false, silent: Boolean = false) {
        scope.launch {
            if (!silent) isLoadingConfig = true
            configError = null
            if (subRepo != null) {
                repo.saveActiveRepoUrl(subRepo.url)
            } else {
                activeRepoEntry = null
                val cachedSubCfg = repo.getCachedConfig(sub.id)
                if (cachedSubCfg != null && cachedSubCfg.sites.isNotEmpty()) {
                    applyLoadedConfig(cachedSubCfg, preferFirstSite = preferFirstSite)
                } else {
                    parsedConfig = null
                    vodItems = emptyList()
                    categories = emptyList()
                }
            }
            val res = runCatching { repo.loadConfig(sub, overrideUrl = subRepo?.url) }
            if (res.isSuccess) {
                val cfg = res.getOrThrow()
                if (subRepo == null && cfg.repos.isNotEmpty() && cfg.sites.isEmpty()) {
                    // 多仓模式：先保留全部集成源到左上角下拉菜单；若未强制重置，优先尝试上次选中的子仓，失败再从第一个开始试
                    parsedConfig = cfg
                    val savedRepoUrl = if (preferFirstSite) "" else repo.getSavedActiveRepoUrl()
                    val savedEntry = if (savedRepoUrl.isNotEmpty()) cfg.repos.firstOrNull { it.url == savedRepoUrl } else null
                    val candidateRepos = buildList {
                        if (savedEntry != null) add(savedEntry)
                        cfg.repos.filter { it.url != savedEntry?.url }.take(5).forEach { add(it) }
                    }
                    var loadedInner: TvBoxParsedConfig? = null
                    var chosenEntry: TvBoxRepoEntry? = null
                    for (candidate in candidateRepos) {
                        val inner = runCatching { repo.loadConfig(sub, overrideUrl = candidate.url) }.getOrNull()
                        if (inner != null) {
                            if (inner.sites.isNotEmpty()) {
                                loadedInner = inner
                                chosenEntry = candidate
                                break
                            } else if (inner.repos.isNotEmpty()) {
                                val nestedFirst = inner.repos.first()
                                val deep = runCatching { repo.loadConfig(sub, overrideUrl = nestedFirst.url) }.getOrNull()
                                if (deep != null && deep.sites.isNotEmpty()) {
                                    loadedInner = deep.copy(repos = inner.repos)
                                    chosenEntry = nestedFirst
                                    break
                                }
                            }
                        }
                    }
                    if (loadedInner != null && chosenEntry != null) {
                        activeRepoEntry = chosenEntry
                        repo.saveActiveRepoUrl(chosenEntry.url)
                        val finalRepos = if (loadedInner.repos.isEmpty()) cfg.repos else loadedInner.repos
                        val useSavedSite = !preferFirstSite && savedEntry != null && chosenEntry.url == savedEntry.url
                        applyLoadedConfig(loadedInner.copy(repos = finalRepos), preferFirstSite = !useSavedSite)
                    } else {
                        activeRepoEntry = cfg.repos.first()
                        configError = "多仓已加载（共 ${cfg.repos.size} 个源），请点击左上角切换其他集成源"
                    }
                } else {
                    activeRepoEntry = subRepo
                    val preservedRepos = if (subRepo != null && cfg.repos.isEmpty()) parsedConfig?.repos.orEmpty() else cfg.repos
                    applyLoadedConfig(cfg.copy(repos = preservedRepos), preferFirstSite = preferFirstSite)
                }
            } else {
                val errMsg = res.exceptionOrNull()?.message ?: "配置加载失败"
                if (parsedConfig == null) {
                    val fallbackCfg = TvBoxParsedConfig(sites = TvBoxRepository.BUILTIN_DIRECT_CMS_SITES)
                    applyLoadedConfig(fallbackCfg, preferFirstSite = true)
                    configError = "$errMsg（已自动切换内置直连片源）"
                } else {
                    configError = errMsg
                }
            }
            isLoadingConfig = false
        }
    }

    LaunchedEffect(Unit) {
        com.jaben.jtv.data.TvThemeManager.init(context)
        scope.launch {
            com.jaben.jtv.data.TvThemeManager.syncSunriseSunsetFromNetwork(context)
        }
        scope.launch {
            var lastSunSyncDay = java.util.Calendar.getInstance().get(java.util.Calendar.DAY_OF_YEAR)
            while (true) {
                kotlinx.coroutines.delay(60_000L)
                val todayDay = java.util.Calendar.getInstance().get(java.util.Calendar.DAY_OF_YEAR)
                if (todayDay != lastSunSyncDay) {
                    lastSunSyncDay = todayDay
                    com.jaben.jtv.data.TvThemeManager.syncSunriseSunsetFromNetwork(context)
                } else {
                    com.jaben.jtv.data.TvThemeManager.refreshAutoTheme()
                }
            }
        }
        // 仅在首次未整理过站点库时延迟自动整理，避免每次启动后台大并发拉源造成首页操作卡顿
        scope.launch {
            kotlinx.coroutines.delay(6_000L)
            val existingMerged = withContext(Dispatchers.IO) { repo.getMergedSitesConfig() }
            val needsAdultCleanup = withContext(Dispatchers.IO) { repo.hasUncommentedAdultSitesInMergedConfig() }
            if (existingMerged.isEmpty() || needsAdultCleanup) {
                repo.startOrganizeAllSources()
            }
        }
        val activeSub = subscriptions.firstOrNull { it.id == activeSubId } ?: subscriptions.first()
        val cached = parsedConfig
        val hasCachedSites = cached != null && cached.sites.isNotEmpty()
        if (cached != null) {
            if (cached.sites.isNotEmpty()) {
                applyLoadedConfig(cached)
            } else if (cached.repos.isNotEmpty()) {
                parsedConfig = cached
            }
        }
        if (hasCachedSites) {
            scope.launch {
                kotlinx.coroutines.delay(2_500L)
                loadSubscription(activeSub, silent = true)
            }
        } else {
            loadSubscription(activeSub)
        }
    }

    fun isDirectMediaUrl(url: String): Boolean {
        val lower = url.trim().lowercase(Locale.ROOT)
        if (lower.startsWith("content://") || lower.startsWith("file://") || lower.startsWith("/") || lower.startsWith("data:application/dash+xml")) {
            return true
        }
        val cleanPath = lower.substringBefore('?').substringBefore('#')
        val exts = listOf(".m3u8", ".mp4", ".mpd", ".mkv", ".ts", ".mov", ".m4v", ".avi", ".flv", ".webm", ".wmv", ".3gp", ".mpg", ".mpeg", ".rmvb", ".rm", ".vob")
        return exts.any { cleanPath.endsWith(it) || lower.contains("$it?") }
    }


    fun sortSourceCandidatesBySpeed(items: List<VodItem>): List<VodItem> {
        return items.sortedWith(
            compareByDescending<VodItem> { if (it.speedKbps > 0.0) it.speedKbps else -1.0 }
                .thenByDescending { if (repo.isCloudDriveHint("${it.siteName} ${it.siteKey}")) 1 else 0 }
                .thenBy { if (it.latencyMs > 0) it.latencyMs else Int.MAX_VALUE }
        )
    }

    fun playEpisode(detail: VodDetail, lineIdx: Int, epIdx: Int, seekMs: Long = 0L, isAutoFailover: Boolean = false) {
        // 进入大码率/大体积播放前适当收缩海报位图缓存，为 20GB+ 影片索引表与解码缓冲腾出堆内存，降低 OOM 闪退概率
        runCatching {
            tvBoxImageCache.trimToSize(16)
            tvBoxTitlePosterCache.trimToSize(12)
        }
        triggerDailyWallBackgroundRefreshIfNeeded()
        val lines = detail.playLines
        if (lines.isEmpty()) return
        var safeLine = lineIdx.coerceIn(0, lines.lastIndex)
        if (!isAutoFailover && lineIdx == 0 && lines.size > 1 && lines[0].flag != "本地文件") {
            val firstEps = lines[0].episodes
            val firstUrl = firstEps.getOrNull(epIdx.coerceIn(0, (firstEps.size - 1).coerceAtLeast(0)))?.url.orEmpty()
            if (!isDirectMediaUrl(firstUrl)) {
                val directIdx = lines.indices.firstOrNull { li ->
                    val epsLi = lines[li].episodes
                    epsLi.isNotEmpty() && isDirectMediaUrl(epsLi[epIdx.coerceIn(0, epsLi.lastIndex)].url)
                }
                if (directIdx != null) safeLine = directIdx
            }
        }
        val eps = lines[safeLine].episodes
        if (eps.isEmpty()) return
        val safeEp = epIdx.coerceIn(0, eps.lastIndex)
        val ep = eps[safeEp]

        if (!isAutoFailover) {
            triedLineIndices.clear()
            userPaused = false
        } else if (!userPaused) {
            sharedExoPlayer.playWhenReady = true
            sharedExoPlayer.play()
        }
        triedLineIndices.add(safeLine)
        triedSiteKeys.add(detail.item.siteKey)

        if (!isAutoFailover && resolvedStreamUrl.isNotBlank() && (currentLineIndex != safeLine || currentEpisodeIndex != safeEp)) {
            val prevEpObj = lines.getOrNull(currentLineIndex)?.episodes?.getOrNull(currentEpisodeIndex)
            val prevPos = runCatching { activeExoPlayer.currentPosition.coerceAtLeast(0L) }.getOrDefault(0L)
            val prevDur = runCatching { activeExoPlayer.duration.coerceAtLeast(0L) }.getOrDefault(0L)
            val prevEpKey = "${detail.item.siteKey}|${detail.item.vodId}|$currentLineIndex|$currentEpisodeIndex"
            val skipSaveBecauseCleared = justClearedEpKey == prevEpKey
            if (skipSaveBecauseCleared) justClearedEpKey = ""
            if (!skipSaveBecauseCleared && prevEpObj != null && prevPos > 3000L) {
                repo.saveEpisodeProgress(detail.item.vodName, prevEpObj.name, currentEpisodeIndex, prevPos, prevDur)
            }
            // 换集前立即停止旧媒体，彻底阻止旧集剩余帧在切集间隙触发进度写入或片尾连播
            runCatching {
                activeExoPlayer.playWhenReady = false
                activeExoPlayer.stop()
                activeExoPlayer.clearMediaItems()
            }
        }
        val effectiveSeekMs = if (!isAutoFailover && seekMs <= 0L) {
            repo.findSavedEpisodePosition(detail.item.vodName, ep.name, safeEp)
        } else {
            seekMs
        }
        currentLineIndex = safeLine
        currentEpisodeIndex = safeEp
        initialSeekMs = effectiveSeekMs

        playerPrefs = TvBoxPlayerPreferences.loadForShow(context, detail.item.vodName)
        val token = ++activePlaybackToken
        failoverJob?.cancel()

        val seriesOffset = danmakuMgr.getSeriesOffsetSec(detail.item.vodName)
        if (danmakuSettings.offsetSec != seriesOffset) {
            danmakuSettings = danmakuSettings.copy(offsetSec = seriesOffset)
        }
        val curEpForSub = lines.getOrNull(safeLine)?.episodes?.getOrNull(safeEp)?.name.orEmpty()
        val legacySubEpKey = "${detail.item.siteKey}|${detail.item.vodName.trim()}|${curEpForSub.trim()}"
        val subEpKey = subtitleMgr.buildCrossSiteEpisodeKey(detail.item.vodName, curEpForSub, safeEp)
        val subFallbackOffset = subtitleMgr.getSeriesOffsetSec(detail.item.vodName)
        subtitleCues = emptyList()
        currentSubtitleName = ""
        if (subtitleSettings.offsetSec != subFallbackOffset) {
            subtitleSettings = subtitleSettings.copy(offsetSec = subFallbackOffset)
        }
        scope.launch {
            val remembered = subtitleMgr.loadRememberedSubtitle(subEpKey)
                ?: subtitleMgr.loadRememberedSubtitle(legacySubEpKey)
            if (activePlaybackToken == token && remembered != null && remembered.cues.isNotEmpty()) {
                subtitleCues = remembered.cues
                currentSubtitleName = remembered.displayName
                if (subtitleSettings.offsetSec != remembered.offsetSec) {
                    subtitleSettings = subtitleSettings.copy(offsetSec = remembered.offsetSec)
                }
            }
        }
        val rawUrl = ep.url.trim()
        val curPlaySite = (if (detail.item.siteApi.isNotEmpty()) {
            parsedConfig?.sites?.firstOrNull { it.effectiveApi == detail.item.siteApi }
                ?: knownSitesByApi[detail.item.siteApi]
                ?: TvBoxRepository.BUILTIN_DIRECT_CMS_SITES.firstOrNull { it.effectiveApi == detail.item.siteApi }
        } else null)
            ?: parsedConfig?.sites?.firstOrNull { it.key == detail.item.siteKey }
            ?: knownSitesByKey[detail.item.siteKey]
            ?: TvBoxRepository.BUILTIN_DIRECT_CMS_SITES.firstOrNull { it.key == detail.item.siteKey }
            ?: activeSite
        tvBoxActivePlayHeaders.set(emptyMap())
        var isResolvingSpiderPlay = false
        if (detail.item.siteKey == "__openlist__") {
            val allOlAccounts = com.jaben.jtv.data.OpenListClient.loadAccounts(context)
            val normDetailApi = detail.item.siteApi.trim().trimEnd('/')
            val activeOlCreds = allOlAccounts.firstOrNull {
                normDetailApi.isNotBlank() && it.serverUrl.trim().trimEnd('/').equals(normDetailApi, ignoreCase = true)
            } ?: allOlAccounts.firstOrNull {
                openListLastAccountId.isNotBlank() && it.id == openListLastAccountId
            } ?: allOlAccounts.firstOrNull {
                openListCreds.id.isNotBlank() && it.id == openListCreds.id
            } ?: openListCreds
            if (activeOlCreds.serverUrl.isNotBlank()) {
                openListCreds = activeOlCreds
                if (activeOlCreds.id.isNotBlank()) openListLastAccountId = activeOlCreds.id
            }
            if (rawUrl.isNotBlank()) {
                val effAccId = activeOlCreds.id.ifBlank { openListLastAccountId }
                val saveSrv = activeOlCreds.serverUrl
                scope.launch(Dispatchers.IO) {
                    OpenListLastWatchedStore.save(context, effAccId, saveSrv, rawUrl)
                }
                val normFile = rawUrl.trim().replace(Regex("/+"), "/").trimEnd('/')
                val slashIdx = normFile.lastIndexOf('/')
                val parentDir = if (slashIdx <= 0) "/" else normFile.substring(0, slashIdx)
                openListFocusedPathMap = openListFocusedPathMap + (parentDir to rawUrl)
            }
            isResolvingSpiderPlay = true
            sharedExoPlayer.stop()
            sharedExoPlayer.clearMediaItems()
            resolvedStreamUrl = ""
            sniffingWebUrl = null
            scope.launch {
                val olRes = try {
                    com.jaben.jtv.data.OpenListClient.getFile(context, activeOlCreds, rawUrl)
                } finally {
                    isResolvingSpiderPlay = false
                }
                if (activePlaybackToken == token) {
                    olRes.onSuccess { fileDetail ->
                        if (fileDetail.rawUrl.isNotBlank()) {
                            tvBoxActivePlayHeaders.set(fileDetail.headers)
                            resolvedStreamUrl = fileDetail.rawUrl
                        } else {
                            Toast.makeText(context, "OpenList 未返回有效播放地址", Toast.LENGTH_SHORT).show()
                        }
                    }.onFailure { err ->
                        Toast.makeText(context, err.message ?: "获取 OpenList 播放地址失败", Toast.LENGTH_SHORT).show()
                    }
                }
            }
        } else if (detail.item.siteKey == "__local__" || isDirectMediaUrl(rawUrl)) {
            sniffingWebUrl = null
            resolvedStreamUrl = if (rawUrl.startsWith("/")) android.net.Uri.fromFile(java.io.File(rawUrl)).toString() else rawUrl
        } else if (curPlaySite != null && (curPlaySite.isSpiderPlugin || curPlaySite.isPythonSpider || curPlaySite.isJsSpider) && !curPlaySite.isHttpDirectSupported) {
            isResolvingSpiderPlay = true
            sharedExoPlayer.stop()
            sharedExoPlayer.clearMediaItems()
            resolvedStreamUrl = ""
            sniffingWebUrl = null
            val lineFlag = lines[safeLine].flag
            scope.launch {
                val spRes = try {
                    kotlinx.coroutines.withTimeoutOrNull(25_000L) {
                        repo.resolveSpiderPlayInfo(curPlaySite, lineFlag, rawUrl)
                    }
                } finally {
                    isResolvingSpiderPlay = false
                }
                if (activePlaybackToken == token) {
                    if (spRes != null && spRes.url.isNotBlank() && !spRes.needsParse) {
                        tvBoxActivePlayHeaders.set(spRes.headers)
                        resolvedStreamUrl = spRes.url
                    } else {
                        if (spRes != null && spRes.headers.isNotEmpty()) {
                            tvBoxActivePlayHeaders.set(spRes.headers)
                        }
                        val targetRaw = spRes?.url?.takeIf { it.isNotBlank() } ?: rawUrl
                        val parsePrefix = parsedConfig?.parses?.firstOrNull { it.type == 0 || it.type == 1 }?.url
                            ?: curPlaySite.playUrl.takeIf { it.isNotBlank() }
                        val candidateSniff = if (!parsePrefix.isNullOrBlank() && !targetRaw.startsWith(parsePrefix)) "$parsePrefix$targetRaw" else targetRaw
                        if (candidateSniff.startsWith("http://", ignoreCase = true) || candidateSniff.startsWith("https://", ignoreCase = true)) {
                            sniffingWebUrl = candidateSniff
                        } else {
                            sniffingWebUrl = null
                        }
                    }
                }
            }
        } else {
            val parsePrefix = parsedConfig?.parses?.firstOrNull { it.type == 0 || it.type == 1 }?.url
                ?: activeSite?.playUrl?.takeIf { it.isNotBlank() }
            val snifferTarget = if (!parsePrefix.isNullOrBlank() && !rawUrl.startsWith(parsePrefix)) {
                "$parsePrefix$rawUrl"
            } else {
                rawUrl
            }
            sharedExoPlayer.stop()
            sharedExoPlayer.clearMediaItems()
            resolvedStreamUrl = ""
            sniffingWebUrl = snifferTarget
        }

        if (detail.item.siteKey == "__local__" || detail.item.siteKey == "__openlist__") {
            failoverJob = null
        } else failoverJob = scope.launch {
            try {
            // 若插件正在等待网盘扫码/解析，额外宽限等待不中途强切
            var spiderWaitSteps = 0
            while (isResolvingSpiderPlay && spiderWaitSteps < 150) {
                kotlinx.coroutines.delay(500L)
                spiderWaitSteps++
                if (activePlaybackToken != token || selectedDetail == null || userPaused) return@launch
            }
            // 未加载出影片时长时 8s 触发换源；若已明确报错（如 403/404/失效）则在 1s 后立即自动换源
            for (step in 0 until 16) {
                kotlinx.coroutines.delay(500L)
                if (activePlaybackToken != token || selectedDetail == null || userPaused) return@launch
                if (sharedExoPlayer.isPlaying || (sharedExoPlayer.playbackState == Player.STATE_READY && sharedExoPlayer.currentPosition > 300L)) {
                    repo.recordSitePlayOutcome(detail.item.siteKey, true)
                    return@launch
                }
                if (step >= 2 && !isProbingStream && sharedExoPlayer.playerError != null) {
                    repo.recordSitePlayOutcome(detail.item.siteKey, false)
                    break
                }
            }
            if (activePlaybackToken != token || selectedDetail == null || userPaused) return@launch
            val hasDurationOrBuffer = sharedExoPlayer.playerError == null && (sharedExoPlayer.duration > 0L || sharedExoPlayer.bufferedPosition > 500L)
            if (hasDurationOrBuffer) {
                for (extra in 0 until 24) {
                    kotlinx.coroutines.delay(500L)
                    if (activePlaybackToken != token || selectedDetail == null || userPaused) return@launch
                    if (sharedExoPlayer.isPlaying || (sharedExoPlayer.playbackState == Player.STATE_READY && sharedExoPlayer.currentPosition > 300L)) {
                        return@launch
                    }
                    if (!isProbingStream && sharedExoPlayer.playerError != null) {
                        repo.recordSitePlayOutcome(detail.item.siteKey, false)
                        break
                    }
                }
            }
            if (activePlaybackToken != token || selectedDetail == null) return@launch

            // 1. 先自动切换当前站点下一线路（优先直连线路）
            val untriedLines = lines.indices.filter { it !in triedLineIndices }
            val nextLine = untriedLines.firstOrNull { li ->
                val epsLi = lines[li].episodes
                epsLi.isNotEmpty() && isDirectMediaUrl(epsLi[safeEp.coerceIn(0, epsLi.lastIndex)].url)
            } ?: untriedLines.firstOrNull()
            if (nextLine != null) {
                Toast.makeText(context, "当前线路加载超时，自动切换线路 ${nextLine + 1}", Toast.LENGTH_SHORT).show()
                playEpisode(detail, nextLine, safeEp, seekMs, isAutoFailover = true)
                return@launch
            }

            // 2. 线路均不可用 -> 自动切换当前搜索/站内同片名其他站点
            val title = detail.item.vodName.trim()
            var siteCandidates = sortSourceCandidatesBySpeed(
                searchResultItems.filter {
                    it.vodName.trim().equals(title, ignoreCase = true) && it.siteKey !in triedSiteKeys
                }
            )
            val mergedForLookup = repo.getSearchableMergedSites(parsedConfig?.sites.orEmpty())
            mergedForLookup.forEach { knownSitesByKey[it.key] = it; knownSitesByApi[it.effectiveApi] = it }
            if (siteCandidates.isEmpty()) {
                val found = repo.searchSitesConcurrently(sites = mergedForLookup.take(24), keyword = title, threads = tvSearchThreads)
                siteCandidates = found.filter {
                    it.vodName.trim().equals(title, ignoreCase = true) && it.siteKey !in triedSiteKeys
                }
            }
            for (cand in siteCandidates.take(8)) {
                triedSiteKeys.add(cand.siteKey)
                val candSite = (if (cand.siteApi.isNotEmpty()) {
                    parsedConfig?.sites?.firstOrNull { it.effectiveApi == cand.siteApi }
                        ?: knownSitesByApi[cand.siteApi]
                        ?: mergedForLookup.firstOrNull { it.effectiveApi == cand.siteApi }
                } else null)
                    ?: parsedConfig?.sites?.firstOrNull { it.key == cand.siteKey }
                    ?: knownSitesByKey[cand.siteKey]
                    ?: mergedForLookup.firstOrNull { it.key == cand.siteKey }
                    ?: TvBoxRepository.BUILTIN_DIRECT_CMS_SITES.firstOrNull { it.key == cand.siteKey }
                    ?: continue
                val nextDetail = runCatching { repo.fetchVodDetail(candSite, cand.vodId) }.getOrNull()
                if (nextDetail != null && nextDetail.playLines.isNotEmpty()) {
                    if (activePlaybackToken != token || selectedDetail == null) return@launch
                    triedLineIndices.clear()
                    selectedDetail = nextDetail
                    Toast.makeText(context, "当前站点较慢，已切换「${cand.siteName.ifBlank { cand.siteKey }}」", Toast.LENGTH_SHORT).show()
                    playEpisode(nextDetail, 0, safeEp, seekMs, isAutoFailover = true)
                    return@launch
                }
            }

            // 3. 站内站点均不可用 -> 自动切换其他订阅源（含多仓子仓）
            for (sub in subscriptions) {
                if (sub.id in triedSubIds) continue
                triedSubIds.add(sub.id)
                val cfg = runCatching { repo.loadConfig(sub) }.getOrNull() ?: continue
                val candidateConfigs = buildList {
                    if (cfg.sites.isNotEmpty()) add(sub.name to cfg)
                    for (r in cfg.repos.take(4)) {
                        val inner = runCatching { repo.loadConfig(sub, overrideUrl = r.url) }.getOrNull()
                        if (inner != null && inner.sites.isNotEmpty()) {
                            add("${sub.name}·${r.name}" to inner)
                        }
                    }
                }
                for ((label, subCfg) in candidateConfigs) {
                    val subSites = subCfg.sites.filter { it.isHttpDirectSupported && it.searchable && it.key !in triedSiteKeys }
                    if (subSites.isEmpty()) continue
                    val found = repo.searchSitesConcurrently(sites = subSites.take(20), keyword = title, threads = tvSearchThreads)
                        .filter { it.vodName.trim().equals(title, ignoreCase = true) }
                    for (cand in found.take(3)) {
                        triedSiteKeys.add(cand.siteKey)
                        val candSite = subSites.firstOrNull { it.key == cand.siteKey } ?: continue
                        knownSitesByKey[candSite.key] = candSite
                        val nextDetail = runCatching { repo.fetchVodDetail(candSite, cand.vodId) }.getOrNull()
                        if (nextDetail != null && nextDetail.playLines.isNotEmpty()) {
                            if (activePlaybackToken != token || selectedDetail == null) return@launch
                            triedLineIndices.clear()
                            selectedDetail = nextDetail
                            Toast.makeText(context, "已自动切换片源「$label」", Toast.LENGTH_SHORT).show()
                            playEpisode(nextDetail, 0, safeEp, seekMs, isAutoFailover = true)
                            return@launch
                        }
                    }
                }
            }
            } catch (ce: kotlinx.coroutines.CancellationException) {
                throw ce
            } catch (_: Throwable) {
            }
        }

        // 记录历史（放到 IO 线程同步 commit 落盘，避免阻塞视频渲染主线程）
        val initHistoryRecord = TvBoxWatchHistory(
            siteKey = detail.item.siteKey,
            siteName = detail.item.siteName,
            vodId = detail.item.vodId,
            vodName = detail.item.vodName,
            vodPic = detail.item.vodPic,
            episodeName = ep.name,
            lineIndex = safeLine,
            episodeIndex = safeEp,
            positionMs = effectiveSeekMs,
            updatedAtMs = System.currentTimeMillis()
        )
        scope.launch(Dispatchers.IO) {
            repo.saveWatchHistory(initHistoryRecord)
        }

        danmakuComments = emptyList()
        danmakuLabel = ""

        // 本地已下载视频优先加载本地缓存弹幕
        if (detail.item.siteKey == "__local__") {
            val cleanVod = detail.item.vodName.replace(Regex("[\\/:*?\"<>|]"), "_").trim()
            val cleanEp = ep.name.replace(Regex("[\\/:*?\"<>|]"), "_").trim()
            val ext = ep.url.substringAfterLast('.', "mp4").substringBefore('?').lowercase().ifBlank { "mp4" }
            val primaryKey = "${cleanVod}_${cleanEp}.$ext"
            val dmKeyCandidates = listOf(primaryKey, "${cleanVod}_${cleanEp}.mp4", "${cleanVod}_${cleanEp}.ts", ep.name)
            val localDm = dmKeyCandidates.firstNotNullOfOrNull { k ->
                danmakuMgr.loadLocalDanmaku(k).takeIf { it.isNotEmpty() }
            }.orEmpty()
            danmakuComments = localDm
            danmakuLabel = if (localDm.isNotEmpty()) "本地弹幕 (${localDm.size}条)" else ""
            isLoadingDanmaku = false
            if (localDm.isEmpty()) {
                scope.launch {
                    isLoadingDanmaku = true
                    val res = runCatching {
                        danmakuMgr.autoFetchDanmaku(detail.item.vodName, ep.name, safeEp)
                    }.getOrNull()
                    if (activePlaybackToken != token) return@launch
                    if (res != null && res.second.isNotEmpty()) {
                        danmakuMgr.saveLocalDanmaku(primaryKey, res.second)
                        danmakuComments = res.second
                        danmakuLabel = res.first.ifBlank { "本地弹幕 (${res.second.size}条)" }
                    }
                    isLoadingDanmaku = false
                }
            }
            return
        }

        // 自动匹配并加载 LogVar 弹幕
        scope.launch {
            isLoadingDanmaku = true
            danmakuComments = emptyList()
            danmakuLabel = ""
            val res = runCatching {
                danmakuMgr.autoFetchDanmaku(detail.item.vodName, ep.name, safeEp)
            }.getOrNull()
            if (activePlaybackToken != token) return@launch
            if (res != null) {
                danmakuLabel = res.first
                danmakuComments = res.second
            }
            isLoadingDanmaku = false
        }
    }

    fun normalizeEpKey(name: String): String {
        val clean = name.trim().lowercase(Locale.ROOT)
        val num = Regex("\\d+").find(clean)?.value?.toIntOrNull()
        return if (num != null) "ep_$num" else clean
    }

    fun openDownloadedFolder(folderTitle: String, folderItems: List<DownloadTaskItem>, clickedIdx: Int) {
        val valid = folderItems.filter { !it.savedUri.isNullOrBlank() }
        val safeIdx = clickedIdx.coerceIn(0, (valid.size - 1).coerceAtLeast(0))
        val clicked = valid.getOrNull(safeIdx) ?: return
        val localEps = valid.map { d ->
            val epLabel = d.episodeTitle.ifBlank {
                d.fileName.substringBeforeLast('.').substringAfter('_', d.fileName.substringBeforeLast('.'))
            }
            VodEpisode(name = epLabel, url = d.savedUri!!)
        }
        val fakeVod = VodItem(
            vodId = valid.firstNotNullOfOrNull { it.vodId.takeIf { id -> id.isNotBlank() } } ?: "local_${folderTitle.hashCode()}",
            vodName = folderTitle,
            vodPic = "",
            vodRemarks = "本地已下载 (${localEps.size}集)",
            siteKey = "__local__",
            siteName = "本地下载"
        )
        val initialDetail = VodDetail(
            item = fakeVod,
            playLines = listOf(VodPlayLine(flag = "本地文件", episodes = localEps))
        )
        selectedDetail = initialDetail
        triedLineIndices.clear()
        triedSiteKeys.clear()
        triedSubIds.clear()
        sharedExoPlayer.pause()
        sharedExoPlayer.clearMediaItems()
        val savedPos = repo.findSavedEpisodePosition(folderTitle, localEps.getOrNull(safeIdx)?.name.orEmpty(), safeIdx)
        playEpisode(initialDetail, 0, safeIdx, savedPos)
        if (danmakuComments.isEmpty()) {
            val localDm = danmakuMgr.loadLocalDanmaku(clicked.fileName)
            if (localDm.isNotEmpty()) {
                danmakuComments = localDm
                danmakuLabel = "本地弹幕 (${localDm.size}条)"
            }
        }
    }

    LaunchedEffect(Unit) {
        val req = BrowserDownloadManager.pendingTvBoxPlayRequest
        if (req != null) {
            BrowserDownloadManager.pendingTvBoxPlayRequest = null
            openDownloadedFolder(req.folderTitle, req.items, req.clickedIndex)
        }
    }

    var activeSearchJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    fun openVodItem(item: VodItem, resumeLine: Int = 0, resumeEp: Int = 0, resumePosMs: Long = 0L, resumeEpName: String = "") {
        val openToken = ++detailLoadToken
        activeSearchJob?.cancel()
        activeSearchJob = null
        isSearching = false
        isProbingMetrics = false
        failoverJob?.cancel()
        activePlaybackToken++
        runCatching {
            tvBoxImageCache.trimToSize(12)
            tvBoxTitlePosterCache.trimToSize(8)
        }
        runCatching {
            coil.Coil.imageLoader(context).memoryCache?.clear()
        }
        runCatching {
            sharedExoPlayer.stop()
            sharedExoPlayer.clearMediaItems()
        }
        runCatching {
            localExoPlayer.stop()
            localExoPlayer.clearMediaItems()
        }
        resolvedStreamUrl = ""
        sniffingWebUrl = null
        isProbingStream = false
        triedLineIndices.clear()
        triedSiteKeys.clear()
        triedSiteKeys.add(item.siteKey)
        triedSubIds.clear()
        triedSubIds.add(activeSubId)
        scope.launch {
            loadingDetailItemKey = "${item.siteKey}_${item.vodId}"
            isLoadingDetail = true
            if (item.siteKey == "__openlist__") {
                val rawSavedPath = item.vodId.trim().replace(Regex("/+"), "/")
                val videoExtRegex = Regex("""(?i)\.(?:mp4|mkv|avi|ts|m2ts|mov|flv|wmv|webm|rmvb|iso|mpg|mpeg|m4v)$""")
                val isLegacyFilePath = videoExtRegex.containsMatchIn(rawSavedPath)
                val folderPath = (if (isLegacyFilePath) {
                    val idx = rawSavedPath.lastIndexOf('/')
                    if (idx <= 0) "/" else rawSavedPath.substring(0, idx)
                } else rawSavedPath).trimEnd('/').ifBlank { "/" }
                val folderParts = folderPath.split('/').map { it.trim() }.filter { it.isNotBlank() }
                val seasonLike = Regex("""^(?:s\d{1,2}|season\s*\d{1,2}|第[一二三四五六七八九十\d]+[季部])$""", RegexOption.IGNORE_CASE)
                val displayName = folderParts.lastOrNull { !seasonLike.matches(it) }
                    ?: folderParts.lastOrNull()
                    ?: item.vodName.ifBlank { "OpenList" }
                OpenListThumbThrottle.isVideoPlaybackActive = true
                val savedOlAccounts = com.jaben.jtv.data.OpenListClient.loadAccounts(context)
                val targetApiNorm = item.siteApi.trim().trimEnd('/')
                val candidateAccounts = buildList {
                    if (targetApiNorm.isNotBlank()) {
                        savedOlAccounts.firstOrNull {
                            it.serverUrl.trim().trimEnd('/').equals(targetApiNorm, ignoreCase = true)
                        }?.let { add(it) }
                    }
                    savedOlAccounts.firstOrNull { openListLastAccountId.isNotBlank() && it.id == openListLastAccountId }
                        ?.takeIf { c -> none { it.id == c.id } }?.let { add(it) }
                    if (openListCreds.serverUrl.isNotBlank() && none { it.id == openListCreds.id }) {
                        add(savedOlAccounts.firstOrNull { it.id == openListCreds.id } ?: openListCreds)
                    }
                    savedOlAccounts.forEach { acc ->
                        if (acc.serverUrl.isNotBlank() && none { it.id == acc.id }) add(acc)
                    }
                }.ifEmpty { listOf(openListCreds) }
                var matchedOlCreds = candidateAccounts.first()
                var dirRes: Result<List<com.jaben.jtv.data.OpenListItem>> = Result.failure(IllegalStateException("无法读取 OpenList 文件夹"))
                for (candAcc in candidateAccounts) {
                    val attempt = com.jaben.jtv.data.OpenListClient.listDir(context, candAcc, folderPath, refresh = false)
                    if (attempt.isSuccess && attempt.getOrNull().orEmpty().any { it.isVideo }) {
                        matchedOlCreds = com.jaben.jtv.data.OpenListClient.loadAccounts(context)
                            .firstOrNull { it.id == candAcc.id } ?: candAcc
                        dirRes = attempt
                        break
                    }
                    if (dirRes.isFailure) dirRes = attempt
                }
                if (openToken != detailLoadToken) return@launch
                if (dirRes.isSuccess) {
                    openListCreds = matchedOlCreds
                    if (matchedOlCreds.id.isNotBlank()) openListLastAccountId = matchedOlCreds.id
                }
                dirRes.onSuccess { list ->
                    val videoList = list.filter { it.isVideo }
                    if (videoList.isEmpty()) {
                        isLoadingDetail = false
                        OpenListThumbThrottle.isVideoPlaybackActive = false
                        Toast.makeText(context, "该网盘文件夹内未找到视频文件", Toast.LENGTH_SHORT).show()
                        return@onSuccess
                    }
                    val targetIdx = (if (resumeEpName.isNotBlank()) {
                        videoList.indexOfFirst { it.name.equals(resumeEpName, ignoreCase = true) }.takeIf { it >= 0 }
                    } else null) ?: (if (isLegacyFilePath) {
                        videoList.indexOfFirst { it.path == rawSavedPath }.takeIf { it >= 0 }
                    } else null) ?: resumeEp.coerceIn(0, videoList.lastIndex)
                    val episodes = videoList.map { v -> VodEpisode(name = v.name, url = v.path) }
                    val cachedPoster = OpenListPosterScraper.getCachedPoster(context, displayName, folderPath)
                    val initialPic = item.vodPic.ifBlank { cachedPoster.orEmpty() }
                    val syntheticDetail = VodDetail(
                        item = VodItem(
                            vodId = folderPath,
                            vodName = displayName,
                            vodPic = initialPic,
                            vodRemarks = "OpenList · ${videoList.size}集",
                            siteKey = "__openlist__",
                            siteName = "OpenList",
                            siteApi = openListCreds.serverUrl,
                            episodeCount = videoList.size
                        ),
                        playLines = listOf(VodPlayLine(flag = "OpenList", episodes = episodes))
                    )
                    selectedDetail = syntheticDetail
                    isLoadingDetail = false
                    isFullscreen = false
                    playEpisode(syntheticDetail, 0, targetIdx, resumePosMs)
                    scope.launch {
                        val scraped = OpenListPosterScraper.scrapeDetail(context, displayName, folderPath)
                        if (scraped != null && selectedDetail?.item?.vodId == folderPath) {
                            val cur = selectedDetail!!
                            val remarks = buildList {
                                if (scraped.rating.isNotBlank()) add("豆瓣 ${scraped.rating}")
                                add("OpenList · ${videoList.size}集")
                            }.joinToString(" · ")
                            selectedDetail = cur.copy(
                                item = cur.item.copy(
                                    vodPic = scraped.posterUrl.ifBlank { cur.item.vodPic },
                                    vodYear = scraped.year.ifBlank { cur.item.vodYear },
                                    vodArea = scraped.area.ifBlank { cur.item.vodArea },
                                    vodActor = scraped.actor.ifBlank { cur.item.vodActor },
                                    vodDirector = scraped.director.ifBlank { cur.item.vodDirector },
                                    vodContent = scraped.content.ifBlank { cur.item.vodContent },
                                    typeName = scraped.typeName.ifBlank { cur.item.typeName },
                                    vodRemarks = remarks
                                )
                            )
                            if (scraped.posterUrl.isNotBlank()) {
                                repo.updateWatchHistoryPic("__openlist__", folderPath, scraped.posterUrl)
                                watchHistory = repo.getWatchHistory()
                            }
                        }
                    }
                }.onFailure { err ->
                    isLoadingDetail = false
                    OpenListThumbThrottle.isVideoPlaybackActive = false
                    Toast.makeText(context, err.message ?: "无法读取 OpenList 文件夹", Toast.LENGTH_SHORT).show()
                }
                return@launch
            }
            if (item.siteKey == "__douban_hot__") {
                // 豆瓣热门片单：自动跨站聚合搜索可直连站点
                val httpSites = repo.collectHttpDirectSites(parsedConfig?.sites.orEmpty())
                httpSites.forEach { knownSitesByKey[it.key] = it; knownSitesByApi[it.effectiveApi] = it }
                if (httpSites.isEmpty()) {
                    isLoadingDetail = false
                    browserFallbackItem = item
                    return@launch
                }
                val aggregated = coroutineScope {
                    httpSites.take(20).map { s ->
                        async { runCatching { repo.searchSite(s, item.vodName) }.getOrDefault(emptyList()) }
                    }.awaitAll().flatten()
                }
                val match = aggregated.firstOrNull {
                    it.vodName.equals(item.vodName, ignoreCase = true) ||
                        it.vodName.contains(item.vodName, ignoreCase = true) ||
                        (it.vodName.length >= 2 && item.vodName.contains(it.vodName, ignoreCase = true))
                }
                if (match == null) {
                    isLoadingDetail = false
                    browserFallbackItem = item
                    return@launch
                }
                val matchSite = (if (match.siteApi.isNotEmpty()) httpSites.firstOrNull { it.effectiveApi == match.siteApi } else null) ?: httpSites.firstOrNull { it.key == match.siteKey } ?: httpSites.first()
                val detailRes = runCatching { repo.fetchVodDetail(matchSite, match.vodId) }
                if (detailLoadToken != openToken) return@launch
                isLoadingDetail = false
                if (detailRes.isSuccess) {
                    val d = detailRes.getOrThrow()
                    val safeLine = d.playLines.indexOfFirst { it.episodes.isNotEmpty() }.coerceAtLeast(0)
                    val eps = d.playLines.getOrNull(safeLine)?.episodes.orEmpty()
                    val savedSeries = repo.findLastSeriesProgress(d.item.vodName)
                        ?: repo.findLastSeriesProgress(item.vodName)
                    val targetEp = if (savedSeries != null && eps.isNotEmpty()) {
                        val savedKey = repo.normalizeEpisodeKeyForProgress(savedSeries.episodeName)
                        val byKey = if (savedKey.isNotBlank()) eps.indexOfFirst { repo.normalizeEpisodeKeyForProgress(it.name) == savedKey } else -1
                        val byName = if (byKey < 0 && savedSeries.episodeName.isNotBlank()) eps.indexOfFirst { it.name.trim().equals(savedSeries.episodeName.trim(), ignoreCase = true) } else -1
                        when {
                            byKey >= 0 -> byKey
                            byName >= 0 -> byName
                            else -> savedSeries.episodeIndex.coerceIn(0, eps.lastIndex)
                        }
                    } else 0
                    val targetPos = if (savedSeries != null) savedSeries.positionMs else 0L
                    selectedDetail = d
                    playEpisode(d, safeLine, targetEp, targetPos)
                } else {
                    Toast.makeText(context, detailRes.exceptionOrNull()?.message ?: "获取详情失败", Toast.LENGTH_SHORT).show()
                }
            } else {
                var site = (if (item.siteApi.isNotEmpty()) {
                    parsedConfig?.sites?.firstOrNull { it.effectiveApi == item.siteApi }
                        ?: knownSitesByApi[item.siteApi]
                        ?: TvBoxRepository.BUILTIN_DIRECT_CMS_SITES.firstOrNull { it.effectiveApi == item.siteApi }
                } else null)
                    ?: parsedConfig?.sites?.firstOrNull { it.key == item.siteKey }
                    ?: knownSitesByKey[item.siteKey]
                    ?: TvBoxRepository.BUILTIN_DIRECT_CMS_SITES.firstOrNull { it.key == item.siteKey }
                if (site == null) {
                    val collected = repo.getSearchableMergedSites(parsedConfig?.sites.orEmpty())
                    collected.forEach { knownSitesByKey[it.key] = it; knownSitesByApi[it.effectiveApi] = it }
                    site = (if (item.siteApi.isNotEmpty()) collected.firstOrNull { it.effectiveApi == item.siteApi } else null)
                        ?: collected.firstOrNull { it.key == item.siteKey }
                }
                if (site == null) {
                    site = activeSite
                }
                if (site == null) {
                    isLoadingDetail = false
                    return@launch
                }
                val isConfigOrCloudSite = site.name.contains("云盘") ||
                    site.name.contains("配置") ||
                    site.api.contains("Config", ignoreCase = true)
                val itemHint = "${item.vodName} ${item.vodId}".lowercase()
                val isConfigOrCloudItem = isConfigOrCloudSite ||
                    itemHint.contains("网盘") ||
                    itemHint.contains("登入") ||
                    itemHint.contains("登录") ||
                    itemHint.contains("清除") ||
                    itemHint.contains("cookie") ||
                    itemHint.contains("token") ||
                    itemHint.contains("排序")

                val primaryRes = runCatching { repo.fetchVodDetail(site, item.vodId) }
                var detail = primaryRes.getOrNull()?.takeIf { it.playLines.isNotEmpty() }
                var lastErr: Throwable? = primaryRes.exceptionOrNull()
                if (detail == null && !isConfigOrCloudItem) {
                    repo.recordSitePlayOutcome(site.key, false)
                    val mergedAll = repo.getSearchableMergedSites(parsedConfig?.sites.orEmpty())
                    mergedAll.forEach { knownSitesByKey[it.key] = it; knownSitesByApi[it.effectiveApi] = it }
                    val alts = sortSourceCandidatesBySpeed(
                        searchResultItems.filter {
                            it.vodName.trim().equals(item.vodName.trim(), ignoreCase = true) && it.siteKey != item.siteKey
                        }
                    ).take(10)
                    for (alt in alts) {
                        val altSite = (if (alt.siteApi.isNotEmpty()) {
                            parsedConfig?.sites?.firstOrNull { it.effectiveApi == alt.siteApi }
                                ?: knownSitesByApi[alt.siteApi]
                        } else null)
                            ?: parsedConfig?.sites?.firstOrNull { it.key == alt.siteKey }
                            ?: knownSitesByKey[alt.siteKey]
                            ?: TvBoxRepository.BUILTIN_DIRECT_CMS_SITES.firstOrNull { it.key == alt.siteKey }
                            ?: continue
                        val altRes = runCatching { repo.fetchVodDetail(altSite, alt.vodId) }
                        val altDetail = altRes.getOrNull()
                        if (altDetail != null && altDetail.playLines.isNotEmpty()) {
                            detail = altDetail
                            break
                        } else {
                            lastErr = altRes.exceptionOrNull() ?: lastErr
                        }
                    }
                    if (detail == null && item.vodName.isNotBlank()) {
                        val extraSites = mergedAll.filter { it.key != site.key && it.key !in alts.map { a -> a.siteKey } }.take(24)
                        if (extraSites.isNotEmpty()) {
                            val foundAlts = repo.searchSitesConcurrently(
                                sites = extraSites,
                                keyword = item.vodName.trim(),
                                threads = tvSearchThreads
                            ).filter { it.vodName.trim().equals(item.vodName.trim(), ignoreCase = true) }
                            for (alt in foundAlts.take(6)) {
                                val altSite = knownSitesByApi[alt.siteApi]
                                    ?: knownSitesByKey[alt.siteKey]
                                    ?: extraSites.firstOrNull { it.key == alt.siteKey }
                                    ?: continue
                                val altRes = runCatching { repo.fetchVodDetail(altSite, alt.vodId) }
                                val altDetail = altRes.getOrNull()
                                if (altDetail != null && altDetail.playLines.isNotEmpty()) {
                                    detail = altDetail
                                    break
                                } else {
                                    lastErr = altRes.exceptionOrNull() ?: lastErr
                                }
                            }
                        }
                    }
                }
                if (detailLoadToken != openToken) return@launch
                isLoadingDetail = false
                if (detail != null && detail.playLines.any { it.episodes.isNotEmpty() }) {
                    val safeLine = if (detail.playLines.getOrNull(resumeLine)?.episodes?.isNotEmpty() == true) {
                        resumeLine
                    } else {
                        detail.playLines.indexOfFirst { it.episodes.isNotEmpty() }.coerceAtLeast(0)
                    }
                    val eps = detail.playLines.getOrNull(safeLine)?.episodes.orEmpty()
                    val (effectiveEp, effectivePos) = if (resumeEp == 0 && resumePosMs <= 0L && eps.isNotEmpty()) {
                        val savedSeries = repo.findLastSeriesProgress(detail.item.vodName)
                            ?: repo.findLastSeriesProgress(item.vodName)
                        if (savedSeries != null) {
                            val savedKey = repo.normalizeEpisodeKeyForProgress(savedSeries.episodeName)
                            val byKey = if (savedKey.isNotBlank()) eps.indexOfFirst { repo.normalizeEpisodeKeyForProgress(it.name) == savedKey } else -1
                            val byName = if (byKey < 0 && savedSeries.episodeName.isNotBlank()) eps.indexOfFirst { it.name.trim().equals(savedSeries.episodeName.trim(), ignoreCase = true) } else -1
                            val matchedEp = when {
                                byKey >= 0 -> byKey
                                byName >= 0 -> byName
                                else -> savedSeries.episodeIndex.coerceIn(0, eps.lastIndex)
                            }
                            matchedEp to savedSeries.positionMs
                        } else {
                            resumeEp to resumePosMs
                        }
                    } else {
                        resumeEp to resumePosMs
                    }
                    selectedDetail = detail
                    playEpisode(detail, safeLine, effectiveEp, effectivePos)
                } else if (isConfigOrCloudItem) {
                    val isClearAction = itemHint.contains("清除") || itemHint.contains("清理") ||
                        ((itemHint.contains("cookie") || itemHint.contains("token")) && (itemHint.contains("清") || itemHint.contains("删") || itemHint.contains("重置")))
                    if (isClearAction) {
                        val clearedLabels = mutableListOf<String>()
                        if (itemHint.contains("阿里") || itemHint.contains("阿狸") || itemHint.contains("ali")) {
                            TvBoxCloudDriveAuthManager.clearCredential(context, CloudDriveType.ALI)
                            clearedLabels += "阿里"
                        }
                        if (itemHint.contains("夸克") || itemHint.contains("夸父") || itemHint.contains("quark")) {
                            TvBoxCloudDriveAuthManager.clearCredential(context, CloudDriveType.QUARK)
                            clearedLabels += "夸克"
                        }
                        if (itemHint.contains("uc") || itemHint.contains("优汐")) {
                            TvBoxCloudDriveAuthManager.clearCredential(context, CloudDriveType.UC)
                            clearedLabels += "UC"
                        }
                        if (itemHint.contains("百度") || itemHint.contains("嘟嘟") || itemHint.contains("baidu")) {
                            TvBoxCloudDriveAuthManager.clearCredential(context, CloudDriveType.BAIDU)
                            clearedLabels += "百度"
                        }
                        if (clearedLabels.isEmpty()) {
                            CloudDriveType.entries.forEach { TvBoxCloudDriveAuthManager.clearCredential(context, it) }
                            clearedLabels += "全部网盘"
                        }
                        repo.clearSpiderInstances()
                        Toast.makeText(context, "已清除${clearedLabels.joinToString("、")}本地 Cookie/Token", Toast.LENGTH_SHORT).show()
                    } else if (itemHint.contains("登入") || itemHint.contains("登录") || itemHint.contains("扫码") || itemHint.contains("网盘")) {
                        kotlinx.coroutines.delay(220)
                        val fg = com.jaben.jtv.JtvApplication.currentForegroundActivity()
                        val pluginDialogShown = fg != null && !fg.hasWindowFocus()
                        if (!pluginDialogShown) {
                            showCloudDriveFallbackDialog = true
                        }
                    }
                } else {
                    Toast.makeText(context, lastErr?.message ?: "该站点暂不可用，请切换其他片源", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    fun performSearch(query: String) {
        val q = query.trim()
        if (q.isEmpty()) return
        triggerDailyWallBackgroundRefreshIfNeeded()
        showTvSearchHistory = false
        tvHistoryExpanded = false
        runCatching { focusManager.clearFocus() }
        tvSearchHistory = repo.addSearchHistory(q)
        activeSearchKeyword = q
        selectedDetail = null
        homeTab = 0
        searchSelectedSiteKey = ""
        isShowingSearchResults = true
        lastFocusedSearchVodKeyRef[0] = null
        searchResultItems = emptyList()
        activeSearchJob?.cancel()
        runCatching {
            tvBoxImageCache.trimToSize(10)
            tvBoxTitlePosterCache.trimToSize(8)
            coil.Coil.imageLoader(context).memoryCache?.clear()
        }
        activeSearchJob = scope.launch {
            try {
                isSearching = true
                repo.clearSearchLogs()
                repo.appendSearchLog("UI发起搜索: \"$q\", activeSub=${activeSubId}, parsedSites=${parsedConfig?.sites?.size ?: 0}")
                val httpSites = repo.collectHttpDirectSites(parsedConfig?.sites.orEmpty())
                httpSites.forEach { knownSitesByKey[it.key] = it; knownSitesByApi[it.effectiveApi] = it }
                val cur = activeSite
                val orderedSites = if (cur != null && cur.isAnySupported) {
                    listOf(cur) + httpSites.filterNot { it.key == cur.key }
                } else {
                    httpSites
                }
                val results = repo.searchSitesConcurrently(
                    sites = orderedSites,
                    keyword = q,
                    threads = tvSearchThreads,
                    onPartialResults = { partial ->
                        withContext(Dispatchers.Main) {
                            if (activeSearchKeyword == q && partial.isNotEmpty()) {
                                searchResultItems = partial
                            }
                        }
                    }
                )
                val finalResults = if (results.isEmpty()) {
                    repo.appendSearchLog("CMS结果为空，回退至豆瓣搜索")
                    val db = repo.searchDoubanSuggest(q)
                    repo.appendSearchLog("豆瓣搜索返回 ${db.size} 条")
                    db
                } else results
                if (activeSearchKeyword == q) {
                    searchResultItems = finalResults
                }
                isSearching = false
                if (results.isNotEmpty() && activeSearchKeyword == q) {
                    isProbingMetrics = true
                    try {
                        repo.probeSearchResultsMetrics(
                            items = finalResults,
                            sites = orderedSites,
                            keyword = q,
                            onUpdated = { enriched ->
                                withContext(Dispatchers.Main) {
                                    if (activeSearchKeyword == q) {
                                        searchResultItems = enriched
                                    }
                                }
                            }
                        )
                    } finally {
                        if (activeSearchKeyword == q) {
                            isProbingMetrics = false
                        }
                    }
                } else {
                    isProbingMetrics = false
                }
            } catch (ce: kotlinx.coroutines.CancellationException) {
                throw ce
            } catch (t: Throwable) {
                repo.appendSearchLog("[SEARCH-ERR] ${t.javaClass.simpleName}: ${t.message}")
                if (activeSearchKeyword == q) {
                    isSearching = false
                    isProbingMetrics = false
                }
            }
        }
    }

    // 处理全屏方向与系统栏
    val activity = remember(context) { context.findActivity() }
    DisposableEffect(isFullscreen) {
        val window = activity?.window
        if (activity != null && window != null) {
            val controller = WindowCompat.getInsetsController(window, window.decorView)
            activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            if (isFullscreen) {
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.P) {
                    window.attributes = window.attributes.apply {
                        layoutInDisplayCutoutMode = android.view.WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                    }
                }
                controller.hide(WindowInsetsCompat.Type.systemBars())
                controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            } else {
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.P) {
                    window.attributes = window.attributes.apply {
                        layoutInDisplayCutoutMode = android.view.WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_DEFAULT
                    }
                }
                controller.show(WindowInsetsCompat.Type.systemBars())
            }
        }
        onDispose {
            if (activity != null && window != null) {
                activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                WindowCompat.getInsetsController(window, window.decorView).show(WindowInsetsCompat.Type.systemBars())
            }
        }
    }

    suspend fun probeDownloadableMediaUrl(url: String): Boolean = withContext(Dispatchers.IO) {
        if (url.isBlank()) return@withContext false
        val isM3u8Url = url.contains(".m3u8", ignoreCase = true)
        runCatching {
            val conn = (java.net.URL(url).openConnection() as java.net.HttpURLConnection).apply {
                connectTimeout = 5000
                readTimeout = 5000
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/126.0.0.0 Mobile Safari/537.36")
                if (!isM3u8Url) {
                    setRequestProperty("Range", "bytes=0-1023")
                }
            }
            val code = conn.responseCode
            val ctype = (conn.contentType ?: "").lowercase()
            if (code !in 200..299 && code != 206) {
                conn.disconnect()
                return@withContext false
            }
            if (ctype.contains("text/html")) {
                conn.disconnect()
                return@withContext false
            }
            val headBytes = ByteArray(4096)
            val n = conn.inputStream.use { it.read(headBytes) }
            conn.disconnect()
            if (n <= 0) return@withContext false
            val headText = String(headBytes, 0, n, Charsets.UTF_8).trim()
            if (headText.startsWith("<html", ignoreCase = true) || headText.startsWith("<!doctype", ignoreCase = true)) {
                return@withContext false
            }
            if (isM3u8Url || headText.startsWith("#EXTM3U")) {
                return@withContext headText.contains("#EXTINF") || headText.contains("#EXT-X-STREAM-INF")
            }
            true
        }.getOrDefault(false)
    }

    val sessionActiveDownloadIds = remember { mutableSetOf<String>() }
    val autoSwitchAttemptsById = remember { mutableMapOf<String, Int>() }
    val activeAutoSwitchIds = remember { mutableSetOf<String>() }
    val triedUrlsById = remember { mutableMapOf<String, MutableSet<String>>() }

    suspend fun autoSwitchDownloadSource(item: DownloadTaskItem, isManual: Boolean = false) {
        if (!activeAutoSwitchIds.add(item.id)) return
        try {
            if (isManual) {
                autoSwitchAttemptsById[item.id] = 0
            }
            val triedSet = triedUrlsById.getOrPut(item.id) { mutableSetOf() }
            if (item.url.isNotBlank()) triedSet.add(item.url)

            val vodTitle = item.vodTitle.ifBlank {
                val base = item.fileName.substringBeforeLast('.')
                if (base.contains('_')) base.substringBeforeLast('_') else base
            }.trim()
            val epTarget = item.episodeTitle.ifBlank {
                val base = item.fileName.substringBeforeLast('.')
                base.substringAfter('_', base)
            }.trim()
            val targetKey = normalizeEpKey(epTarget)
            val targetNum = Regex("\\d+").find(epTarget)?.value?.toIntOrNull()

            dm.setTaskStatusMessage(item.id, DownloadStatus.DOWNLOADING, "正在测速匹配可用下载源...")
            val httpSites = repo.collectHttpDirectSites(parsedConfig?.sites.orEmpty())
            httpSites.forEach { knownSitesByKey[it.key] = it; knownSitesByApi[it.effectiveApi] = it }
            if (httpSites.isEmpty()) {
                dm.setTaskStatusMessage(item.id, DownloadStatus.FAILED, "暂无有效下载源，请换个时间再试")
                return
            }
            val searched = repo.searchSitesConcurrently(sites = httpSites, keyword = vodTitle, threads = tvSearchThreads)
            val exact = searched.filter { it.vodName.trim().equals(vodTitle, ignoreCase = true) }
            val fuzzy = searched.filter { it !in exact && it.vodName.contains(vodTitle, ignoreCase = true) }
            val pool = exact + fuzzy
            if (pool.isEmpty()) {
                dm.setTaskStatusMessage(item.id, DownloadStatus.FAILED, "暂无有效下载源，请换个时间再试")
                return
            }
            val probed = repo.probeSearchResultsMetrics(items = pool, sites = httpSites, keyword = vodTitle, onUpdated = {})
            val ranked = sortSourceCandidatesBySpeed(probed).let { list ->
                val others = list.filter { !(it.siteKey == item.siteKey && it.vodId == item.vodId) }
                val same = list.filter { it.siteKey == item.siteKey && it.vodId == item.vodId }
                others + same
            }.filter { it.speedKbps > 0.0 || it.latencyMs > 0 }
                .ifEmpty { sortSourceCandidatesBySpeed(probed) }

            for ((idx, cand) in ranked.withIndex()) {
                dm.setTaskStatusMessage(
                    item.id,
                    DownloadStatus.DOWNLOADING,
                    "尝试换源 ${idx + 1}/${ranked.size}: ${cand.siteName.ifBlank { cand.siteKey }}"
                )
                val candSite = httpSites.firstOrNull { it.key == cand.siteKey }
                    ?: knownSitesByKey[cand.siteKey]
                    ?: continue
                val detail = runCatching { repo.fetchVodDetail(candSite, cand.vodId) }.getOrNull() ?: continue
                for (line in detail.playLines) {
                    val matchedEp = line.episodes.firstOrNull { normalizeEpKey(it.name) == targetKey }
                        ?: if (targetNum != null) {
                            line.episodes.firstOrNull { Regex("\\d+").find(it.name)?.value?.toIntOrNull() == targetNum }
                                ?: line.episodes.getOrNull((targetNum - 1).coerceAtLeast(0))
                        } else null
                    if (matchedEp == null || matchedEp.url.isBlank()) continue
                    val resolved = matchedEp.url
                    if (resolved.isBlank() || resolved in triedSet) continue
                    if (probeDownloadableMediaUrl(resolved)) {
                        triedSet.add(resolved)
                        dm.replaceSourceAndRestart(
                            id = item.id,
                            newUrl = resolved,
                            siteKey = cand.siteKey,
                            siteApi = cand.siteApi,
                            vodId = cand.vodId
                        )
                        return
                    }
                    triedSet.add(resolved)
                }
            }
            dm.setTaskStatusMessage(item.id, DownloadStatus.FAILED, "暂无有效下载源，请换个时间再试")
        } finally {
            activeAutoSwitchIds.remove(item.id)
        }
    }

    LaunchedEffect(allDownloadItems) {
        for (dlItem in allDownloadItems) {
            val isTvItem = dlItem.vodTitle.isNotBlank() ||
                (dlItem.customDirPath?.contains("TvBoxVideos") == true) ||
                (dlItem.customDirPath?.contains("/Videos/") == true)
            if (!isTvItem) continue
            if (dlItem.status == DownloadStatus.DOWNLOADING) {
                sessionActiveDownloadIds.add(dlItem.id)
            } else if (
                dlItem.status == DownloadStatus.FAILED &&
                dlItem.id in sessionActiveDownloadIds &&
                dlItem.id !in activeAutoSwitchIds &&
                (autoSwitchAttemptsById[dlItem.id] ?: 0) < 6 &&
                dlItem.errorMessage != "暂无有效下载源，请换个时间再试"
            ) {
                autoSwitchAttemptsById[dlItem.id] = (autoSwitchAttemptsById[dlItem.id] ?: 0) + 1
                scope.launch { autoSwitchDownloadSource(dlItem, isManual = false) }
            }
        }
    }

    suspend fun prepareCacheMoreData(folderName: String, folderItems: List<DownloadTaskItem>): TvBoxCacheMoreData? {
        val cleanTitle = folderName.trim()
        if (cleanTitle.isBlank()) return null
        val httpSites = repo.collectHttpDirectSites(parsedConfig?.sites.orEmpty())
        httpSites.forEach { knownSitesByKey[it.key] = it; knownSitesByApi[it.effectiveApi] = it }
        if (httpSites.isEmpty()) return null

        var chosenDetail: VodDetail? = null
        var chosenEps: List<VodEpisode> = emptyList()

        // 快速路径：优先直接使用已下载剧集保存的原站点 ID 秒开详情与剧集列表
        val meta = folderItems.firstOrNull { it.vodId.isNotBlank() && (it.siteKey.isNotBlank() || it.siteApi.isNotBlank()) }
        if (meta != null) {
            val directSite = httpSites.firstOrNull { it.effectiveApi == meta.siteApi && meta.siteApi.isNotBlank() }
                ?: httpSites.firstOrNull { it.key == meta.siteKey && meta.siteKey.isNotBlank() }
                ?: knownSitesByKey[meta.siteKey]
            if (directSite != null) {
                val d = runCatching { repo.fetchVodDetail(directSite, meta.vodId) }.getOrNull()
                val bestLine = d?.playLines?.maxByOrNull { it.episodes.size }
                if (d != null && bestLine != null && bestLine.episodes.isNotEmpty()) {
                    chosenDetail = d
                    chosenEps = bestLine.episodes
                }
            }
        }

        // 若无原站点或已失效，仅并发搜索前 12 个直连站并取首个命中剧集立即弹窗（不做耗时测速）
        if (chosenDetail == null) {
            val searched = repo.searchSitesConcurrently(sites = httpSites.take(12), keyword = cleanTitle, threads = tvSearchThreads)
            val exact = searched.filter { it.vodName.trim().equals(cleanTitle, ignoreCase = true) }
            val pool = exact.ifEmpty { searched.filter { it.vodName.contains(cleanTitle, ignoreCase = true) } }
            for (cand in pool) {
                val candSite = httpSites.firstOrNull { it.key == cand.siteKey } ?: knownSitesByKey[cand.siteKey] ?: continue
                val d = runCatching { repo.fetchVodDetail(candSite, cand.vodId) }.getOrNull() ?: continue
                val bestLine = d.playLines.maxByOrNull { it.episodes.size } ?: continue
                if (bestLine.episodes.isNotEmpty()) {
                    chosenDetail = d
                    chosenEps = bestLine.episodes
                    break
                }
            }
        }

        val finalDetail = chosenDetail ?: return null
        val allForShow = dm.items.value.filter {
            it.status != DownloadStatus.FAILED &&
                it.status != DownloadStatus.CANCELLED &&
                (it.vodTitle.equals(cleanTitle, ignoreCase = true) ||
                    it.fileName.startsWith("${cleanTitle}_", ignoreCase = true))
        }
        val cachedKeys = (folderItems + allForShow)
            .map { it.episodeTitle.ifBlank { it.fileName.substringBeforeLast('.').substringAfter('_', it.fileName.substringBeforeLast('.')) } }
            .map { normalizeEpKey(it) }
            .toSet()
        return TvBoxCacheMoreData(
            folderName = cleanTitle,
            detail = finalDetail,
            episodes = chosenEps,
            rankedCandidates = emptyList(),
            sites = httpSites,
            cachedEpKeys = cachedKeys
        )
    }

    suspend fun startCacheMoreDownload(data: TvBoxCacheMoreData, selectedEps: List<VodEpisode>, downloadDanmaku: Boolean): Int {
        val cleanVod = data.folderName.replace('/', '_').trim()
        val customDir = if (tvShowInGallery) "Download/Jools/Videos/$cleanVod" else "app_private://TvBoxVideos/$cleanVod"
        val liveExistingKeys = dm.items.value.filter {
            it.status != DownloadStatus.FAILED &&
                it.status != DownloadStatus.CANCELLED &&
                (it.vodTitle.equals(cleanVod, ignoreCase = true) ||
                    it.vodTitle.equals(data.folderName, ignoreCase = true) ||
                    it.fileName.startsWith("${cleanVod}_", ignoreCase = true))
        }.map {
            normalizeEpKey(it.episodeTitle.ifBlank { it.fileName.substringBeforeLast('.').substringAfter('_', it.fileName.substringBeforeLast('.')) })
        }.toSet()
        val filteredEps = selectedEps.filter { normalizeEpKey(it.name) !in liveExistingKeys }
        val skippedDupCount = selectedEps.size - filteredEps.size
        if (skippedDupCount > 0) {
            withContext(Dispatchers.Main) {
                Toast.makeText(
                    context,
                    if (filteredEps.isEmpty()) "所选剧集均已存在下载记录" else "已跳过 $skippedDupCount 集已存在下载记录的剧集",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
        if (filteredEps.isEmpty()) return 0

        // 立即为每一集创建可见下载记录（状态：正在搜索可用下载源...），用户无需等待
        val placeholderTasks = filteredEps.map { ep ->
            val cleanEp = ep.name.replace('/', '_').trim()
            val placeholderName = "${cleanVod}_${cleanEp}.mp4"
            val task = dm.createPreparingTask(
                fileName = placeholderName,
                customDirPath = customDir,
                threadCount = tvDownloadThreads,
                vodTitle = cleanVod,
                episodeTitle = cleanEp,
                statusMessage = "正在搜索可用下载源..."
            )
            Triple(ep, task, placeholderName)
        }

        // 后台执行全站搜索与测速排序
        val searched = repo.searchSitesConcurrently(sites = data.sites, keyword = data.folderName, threads = tvSearchThreads)
        val exact = searched.filter { it.vodName.trim().equals(data.folderName, ignoreCase = true) }
        val pool = exact.ifEmpty { searched.filter { it.vodName.contains(data.folderName, ignoreCase = true) } }
        val ranked = if (pool.isNotEmpty()) {
            placeholderTasks.forEach { (_, t, _) ->
                dm.setTaskStatusMessage(t.id, DownloadStatus.DOWNLOADING, "正在测速匹配下载源...")
            }
            val probed = repo.probeSearchResultsMetrics(items = pool, sites = data.sites, keyword = data.folderName, onUpdated = {})
            sortSourceCandidatesBySpeed(probed)
                .filter { it.speedKbps > 0.0 || it.latencyMs > 0 }
                .ifEmpty { sortSourceCandidatesBySpeed(probed) }
        } else {
            data.rankedCandidates
        }
        val detailCache = HashMap<String, VodDetail>()
        var enqueued = 0
        val dmTasks = mutableListOf<Triple<Int, String, String>>()

        for ((ep, placeholderTask, fileName) in placeholderTasks) {
            val epKey = normalizeEpKey(ep.name)
            val epNum = Regex("\\d+").find(ep.name)?.value?.toIntOrNull()
            var pickedUrl = ""
            var pickedCand: VodItem? = null

            for (cand in ranked) {
                val candSite = data.sites.firstOrNull { it.key == cand.siteKey } ?: knownSitesByKey[cand.siteKey] ?: continue
                val cacheKey = "${cand.siteKey}|${cand.vodId}"
                val d = detailCache[cacheKey] ?: runCatching { repo.fetchVodDetail(candSite, cand.vodId) }.getOrNull()?.also {
                    detailCache[cacheKey] = it
                } ?: continue

                for (line in d.playLines) {
                    val matched = line.episodes.firstOrNull { normalizeEpKey(it.name) == epKey }
                        ?: if (epNum != null) {
                            line.episodes.firstOrNull { Regex("\\d+").find(it.name)?.value?.toIntOrNull() == epNum }
                                ?: line.episodes.getOrNull((epNum - 1).coerceAtLeast(0))
                        } else null
                    val rawUrl = matched?.url?.trim().orEmpty()
                    if (!rawUrl.startsWith("http://") && !rawUrl.startsWith("https://")) continue
                    if (probeDownloadableMediaUrl(rawUrl)) {
                        pickedUrl = rawUrl
                        pickedCand = cand
                        break
                    }
                }
                if (pickedUrl.isNotBlank()) break
            }

            if (pickedUrl.isBlank()) {
                val fallbackRaw = ep.url.trim()
                if (fallbackRaw.startsWith("http://") || fallbackRaw.startsWith("https://")) {
                    pickedUrl = fallbackRaw
                    pickedCand = ranked.firstOrNull()
                }
            }
            if (pickedUrl.isBlank()) {
                dm.setTaskStatusMessage(placeholderTask.id, DownloadStatus.FAILED, "暂无有效下载源，请换个时间再试")
                continue
            }

            dm.replaceSourceAndRestart(
                id = placeholderTask.id,
                newUrl = pickedUrl,
                siteKey = pickedCand?.siteKey.orEmpty(),
                siteApi = pickedCand?.siteApi.orEmpty(),
                vodId = pickedCand?.vodId.orEmpty()
            )
            if (downloadDanmaku) {
                dmTasks.add(Triple(enqueued, ep.name, fileName))
            }
            enqueued++
        }

        if (dmTasks.isNotEmpty()) {
            scope.launch(Dispatchers.IO) {
                var savedAny = false
                for ((pos, taskItem) in dmTasks.withIndex()) {
                    val (idx, epName, fileName) = taskItem
                    if (pos > 0) kotlinx.coroutines.delay(250L)
                    val comments = runCatching { danmakuMgr.autoFetchDanmaku(data.folderName, epName, idx).second }.getOrNull().orEmpty()
                    if (comments.isNotEmpty()) {
                        danmakuMgr.saveLocalDanmaku(fileName, comments)
                        savedAny = true
                    }
                }
                if (savedAny) {
                    withContext(Dispatchers.Main) { danmakuCacheVersion++ }
                }
            }
        }
        return enqueued
    }

    fun refreshFullscreenSourcePicker(detail: VodDetail) {
        if (isLoadingFullscreenSources) return
        val title = detail.item.vodName
        if (isSearching && activeSearchKeyword.trim().equals(title.trim(), ignoreCase = true)) {
            return
        }
        scope.launch {
            isLoadingFullscreenSources = true
            val httpSites = repo.getSearchableMergedSites(parsedConfig?.sites.orEmpty())
            httpSites.forEach { knownSitesByKey[it.key] = it; knownSitesByApi[it.effectiveApi] = it }
            val searched = repo.searchSitesConcurrently(sites = httpSites, keyword = title, threads = tvSearchThreads)
            val cleanTitle = title.trim()
            val exact = searched.filter {
                it.vodName.trim().equals(cleanTitle, ignoreCase = true)
            }
            val curEpCount = detail.playLines.maxOfOrNull { it.episodes.size } ?: detail.item.episodeCount
            val curItemWithEp = if (curEpCount > 0) detail.item.copy(episodeCount = curEpCount) else detail.item
            val probed = repo.probeSearchResultsMetrics(
                items = exact,
                sites = httpSites,
                keyword = title,
                onUpdated = { updated ->
                    withContext(Dispatchers.Main) {
                        val list = updated.toMutableList()
                        if (list.none { it.siteKey == detail.item.siteKey && it.vodId == detail.item.vodId }) {
                            list.add(0, curItemWithEp)
                        }
                        fullscreenSourceCandidates = sortSourceCandidatesBySpeed(list)
                    }
                }
            )
            val finalList = probed.toMutableList()
            if (finalList.none { it.siteKey == detail.item.siteKey && it.vodId == detail.item.vodId }) {
                finalList.add(0, curItemWithEp)
            }
            fullscreenSourceCandidates = sortSourceCandidatesBySpeed(finalList)
            isLoadingFullscreenSources = false
        }
    }

    LaunchedEffect(searchResultItems, selectedDetail?.item?.vodName) {
        val curDetail = selectedDetail ?: return@LaunchedEffect
        val cleanTitle = curDetail.item.vodName.trim()
        if (cleanTitle.isEmpty()) return@LaunchedEffect
        val matching = searchResultItems.filter {
            it.vodName.trim().equals(cleanTitle, ignoreCase = true) && it.siteKey != "__douban_hot__"
        }
        if (matching.isNotEmpty()) {
            val curEpCount = curDetail.playLines.maxOfOrNull { it.episodes.size } ?: curDetail.item.episodeCount
            val curItemWithEp = if (curEpCount > 0) curDetail.item.copy(episodeCount = curEpCount) else curDetail.item
            val mergedMap = LinkedHashMap<String, VodItem>()
            fullscreenSourceCandidates.forEach { mergedMap["${it.siteKey}|${it.vodId}"] = it }
            matching.forEach { mergedMap["${it.siteKey}|${it.vodId}"] = it }
            val list = mergedMap.values.toMutableList()
            if (list.none { it.siteKey == curDetail.item.siteKey && it.vodId == curDetail.item.vodId }) {
                list.add(0, curItemWithEp)
            }
            fullscreenSourceCandidates = sortSourceCandidatesBySpeed(list)
        }
    }

    fun openFullscreenSourcePicker(detail: VodDetail) {
        val title = detail.item.vodName
        val cleanTitle = title.trim()
        val existing = searchResultItems.filter {
            it.vodName.trim().equals(cleanTitle, ignoreCase = true) && it.siteKey != "__douban_hot__"
        }
        val curEpCount = detail.playLines.maxOfOrNull { it.episodes.size } ?: detail.item.episodeCount
        val curItemWithEp = if (curEpCount > 0) detail.item.copy(episodeCount = curEpCount) else detail.item
        val initialList = sortSourceCandidatesBySpeed(existing).toMutableList()
        if (initialList.none { it.siteKey == detail.item.siteKey && it.vodId == detail.item.vodId }) {
            initialList.add(0, curItemWithEp)
        }
        fullscreenSourceCandidates = initialList
        showFullscreenSourcePicker = true
        refreshFullscreenSourcePicker(detail)
    }

    fun switchToSourceCandidate(cand: VodItem) {
        val keepPosMs = sharedExoPlayer.currentPosition.coerceAtLeast(0L)
        val keepEp = currentEpisodeIndex
        scope.launch {
            isLoadingDetail = true
            val site = (if (cand.siteApi.isNotEmpty()) {
                parsedConfig?.sites?.firstOrNull { it.effectiveApi == cand.siteApi }
                    ?: knownSitesByApi[cand.siteApi]
                    ?: TvBoxRepository.BUILTIN_DIRECT_CMS_SITES.firstOrNull { it.effectiveApi == cand.siteApi }
            } else null)
                ?: parsedConfig?.sites?.firstOrNull { it.key == cand.siteKey }
                ?: knownSitesByKey[cand.siteKey]
                ?: TvBoxRepository.BUILTIN_DIRECT_CMS_SITES.firstOrNull { it.key == cand.siteKey }
            val nextDetail = if (site != null) runCatching { repo.fetchVodDetail(site, cand.vodId) }.getOrNull() else null
            isLoadingDetail = false
            if (nextDetail != null && nextDetail.playLines.isNotEmpty()) {
                triedLineIndices.clear()
                triedSiteKeys.add(cand.siteKey)
                selectedDetail = nextDetail
                playEpisode(nextDetail, 0, keepEp, keepPosMs)
            } else {
                Toast.makeText(context, "切换片源失败，请尝试其他源", Toast.LENGTH_SHORT).show()
            }
        }
    }

    fun exitDetailPlayer() {
        // 退出播放器前先落盘当前集数与精确进度，防止先 stop/clearMediaItems 导致 onDispose 丢失最后进度
        val exitingDetail = selectedDetail
        if (exitingDetail != null) {
            val exitingEp = exitingDetail.playLines.getOrNull(currentLineIndex)?.episodes?.getOrNull(currentEpisodeIndex)
            if (exitingEp != null) {
                val exitingPos = runCatching { activeExoPlayer.currentPosition.coerceAtLeast(0L) }.getOrDefault(0L)
                val exitingDur = runCatching { activeExoPlayer.duration.coerceAtLeast(0L) }.getOrDefault(0L)
                val exitingState = runCatching { activeExoPlayer.playbackState }.getOrDefault(Player.STATE_IDLE)
                val hasValidExoPos = exitingState == Player.STATE_READY || exitingState == Player.STATE_BUFFERING
                val finalPos = if (hasValidExoPos && exitingPos > 3_000L) exitingPos else initialSeekMs.coerceAtLeast(0L)
                val isNearEnd = exitingDur > 60_000L && finalPos >= exitingDur - 20_000L
                if (!isNearEnd && finalPos > 3_000L) {
                    repo.saveEpisodeProgress(exitingDetail.item.vodName, exitingEp.name, currentEpisodeIndex, finalPos, exitingDur)
                }
                repo.saveWatchHistory(
                    TvBoxWatchHistory(
                        siteKey = exitingDetail.item.siteKey,
                        siteName = exitingDetail.item.siteName,
                        vodId = exitingDetail.item.vodId,
                        vodName = exitingDetail.item.vodName,
                        vodPic = exitingDetail.item.vodPic,
                        episodeName = exitingEp.name,
                        lineIndex = currentLineIndex,
                        episodeIndex = currentEpisodeIndex,
                        positionMs = if (isNearEnd) 0L else finalPos,
                        updatedAtMs = System.currentTimeMillis()
                    )
                )
                watchHistory = repo.getWatchHistory()
            }
        }
        returningFromDetail = true
        failoverJob?.cancel()
        failoverJob = null
        activePlaybackToken++
        userPaused = true
        runCatching {
            sharedExoPlayer.playWhenReady = false
            sharedExoPlayer.stop()
            sharedExoPlayer.clearMediaItems()
        }
        runCatching {
            localExoPlayer.playWhenReady = false
            localExoPlayer.stop()
            localExoPlayer.clearMediaItems()
        }
        selectedDetail = null
        resolvedStreamUrl = ""
        sniffingWebUrl = null
        danmakuComments = emptyList()
        danmakuLabel = ""
    }

    LaunchedEffect(
        activeSite, selectedDetail, currentLineIndex, currentEpisodeIndex,
        subscriptions, activeSubId, parsedConfig, activeRepoEntry, playerPrefs,
        watchHistory, tvSearchHistory, danmakuSettings
    ) {
        LanPushServer.currentStatusSite = activeSite?.name ?: "未配置"
        LanPushServer.currentSubscriptions = subscriptions
        LanPushServer.currentActiveSubId = activeSubId
        LanPushServer.currentRepos = parsedConfig?.repos.orEmpty()
        LanPushServer.currentActiveRepoUrl = activeRepoEntry?.url.orEmpty()
        LanPushServer.currentSites = parsedConfig?.sites.orEmpty()
        LanPushServer.currentActiveSiteKey = activeSite?.key.orEmpty()
        LanPushServer.currentPlayerPrefs = playerPrefs
        LanPushServer.currentWatchHistory = watchHistory
        LanPushServer.currentSearchHistory = tvSearchHistory
        LanPushServer.currentDanmakuOffsetSec = danmakuSettings.offsetSec
        LanPushServer.currentDanmakuEnabled = danmakuSettings.enabled
        val d = selectedDetail
        LanPushServer.currentPlayingTitle = if (d != null) {
            val ep = d.playLines.getOrNull(currentLineIndex)?.episodes?.getOrNull(currentEpisodeIndex)?.name.orEmpty()
            "${d.item.vodName} $ep".trim()
        } else {
            "首页浏览"
        }
    }

    LaunchedEffect(Unit) {
        LanPushServer.events.collect { ev ->
            when (ev) {
                is LanPushEvent.Search -> {
                    selectedDetail = null
                    isFullscreen = false
                    homeTab = 0
                    isOpenListPage = false
                    isSearchPage = true
                    searchQuery = ev.keyword
                    if (ev.autoTrigger) {
                        performSearch(ev.keyword)
                    } else {
                        isShowingSearchResults = false
                    }
                    Toast.makeText(context, "收到手机推送搜片：${ev.keyword}", Toast.LENGTH_SHORT).show()
                }
                is LanPushEvent.ConfigUrl -> {
                    val subName = ev.name.trim().ifBlank { "手机推送源" }
                    val added = repo.addSubscription(subName, ev.url)
                    subscriptions = repo.getSubscriptions()
                    repo.startOrganizeAllSources()
                    repo.setActiveSubscriptionId(added.id)
                    activeSubId = added.id
                    activeRepoEntry = null
                    if (ev.autoLoad) {
                        loadSubscription(added, preferFirstSite = true)
                        Toast.makeText(context, "已接收「$subName」并加载", Toast.LENGTH_SHORT).show()
                    } else {
                        Toast.makeText(context, "已静默添加「$subName」", Toast.LENGTH_SHORT).show()
                    }
                }
                is LanPushEvent.DanmakuKeyword -> {
                    Toast.makeText(context, "收到弹幕关键词：${ev.keyword}", Toast.LENGTH_SHORT).show()
                    scope.launch {
                        isLoadingDanmaku = true
                        val res = runCatching {
                            val curEpName = selectedDetail?.playLines?.getOrNull(currentLineIndex)?.episodes?.getOrNull(currentEpisodeIndex)?.name.orEmpty()
                            danmakuMgr.autoFetchDanmaku(ev.keyword, curEpName, currentEpisodeIndex)
                        }.getOrNull()
                        if (res != null && res.second.isNotEmpty()) {
                            danmakuComments = res.second
                            danmakuLabel = res.first
                        }
                        isLoadingDanmaku = false
                    }
                }
                is LanPushEvent.DirectPlayUrl -> {
                    val directDetail = VodDetail(
                        item = VodItem(
                            vodId = "lan_direct_${ev.url.hashCode()}",
                            vodName = ev.title.ifBlank { "手机推送直链" },
                            siteKey = "__direct__",
                            siteName = "手机直链"
                        ),
                        playLines = listOf(
                            VodPlayLine(
                                flag = "直链播放",
                                episodes = listOf(VodEpisode(name = "第1集", url = ev.url))
                            )
                        )
                    )
                    selectedDetail = directDetail
                    isFullscreen = true
                    playEpisode(directDetail, 0, 0, 0L)
                    Toast.makeText(context, "开始播放手机推送直链", Toast.LENGTH_SHORT).show()
                }
                is LanPushEvent.RemoteAction -> {
                    when (ev.action) {
                        "play_pause" -> {
                            userPaused = !userPaused
                            if (userPaused) {
                                activeExoPlayer.playWhenReady = false
                                activeExoPlayer.pause()
                            } else {
                                activeExoPlayer.playWhenReady = true
                                activeExoPlayer.play()
                            }
                        }
                        "seek_back" -> {
                            val target = (activeExoPlayer.currentPosition - 10_000L).coerceAtLeast(0L)
                            activeExoPlayer.seekTo(target)
                        }
                        "seek_fwd" -> {
                            val dur = activeExoPlayer.duration.coerceAtLeast(0L)
                            val target = (activeExoPlayer.currentPosition + 10_000L).let { if (dur > 0L) it.coerceAtMost(dur) else it }
                            activeExoPlayer.seekTo(target)
                        }
                        "prev_ep" -> {
                            val d = selectedDetail
                            if (d != null && currentEpisodeIndex > 0) {
                                playEpisode(d, currentLineIndex, currentEpisodeIndex - 1, 0L)
                            }
                        }
                        "next_ep" -> {
                            val d = selectedDetail
                            val eps = d?.playLines?.getOrNull(currentLineIndex)?.episodes.orEmpty()
                            if (d != null && currentEpisodeIndex + 1 < eps.size) {
                                playEpisode(d, currentLineIndex, currentEpisodeIndex + 1, 0L)
                            }
                        }
                        "toggle_fullscreen" -> {
                            if (selectedDetail != null) isFullscreen = !isFullscreen
                        }
                        "toggle_danmaku" -> {
                            val updated = danmakuSettings.copy(enabled = !danmakuSettings.enabled)
                            danmakuSettings = updated
                            danmakuMgr.saveSettings(updated.copy(offsetSec = 0f))
                        }
                        "seek_back_30" -> {
                            val target = (activeExoPlayer.currentPosition - 30_000L).coerceAtLeast(0L)
                            activeExoPlayer.seekTo(target)
                        }
                        "vol_up" -> {
                            val am = context.getSystemService(android.content.Context.AUDIO_SERVICE) as android.media.AudioManager
                            am.adjustStreamVolume(android.media.AudioManager.STREAM_MUSIC, android.media.AudioManager.ADJUST_RAISE, android.media.AudioManager.FLAG_SHOW_UI)
                        }
                        "vol_down" -> {
                            val am = context.getSystemService(android.content.Context.AUDIO_SERVICE) as android.media.AudioManager
                            am.adjustStreamVolume(android.media.AudioManager.STREAM_MUSIC, android.media.AudioManager.ADJUST_LOWER, android.media.AudioManager.FLAG_SHOW_UI)
                        }
                        "mute" -> {
                            val am = context.getSystemService(android.content.Context.AUDIO_SERVICE) as android.media.AudioManager
                            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.M) {
                                val nextDir = if (am.isStreamMute(android.media.AudioManager.STREAM_MUSIC)) android.media.AudioManager.ADJUST_UNMUTE else android.media.AudioManager.ADJUST_MUTE
                                am.adjustStreamVolume(android.media.AudioManager.STREAM_MUSIC, nextDir, android.media.AudioManager.FLAG_SHOW_UI)
                            }
                        }
                        "exit_player" -> {
                            if (isFullscreen) isFullscreen = false
                            if (selectedDetail != null) exitDetailPlayer()
                        }
                        "organize_sources" -> {
                            repo.startOrganizeAllSources()
                            Toast.makeText(context, "已开始后台整理全部影视源", Toast.LENGTH_SHORT).show()
                        }
                        "clear_cache" -> {
                            scope.launch {
                                val freed = com.jaben.jtv.data.AppCacheCleaner.clearAllCache(context)
                                Toast.makeText(context, "已清理缓存 ${freed / (1024 * 1024)}MB", Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                }
                is LanPushEvent.SelectSource -> {
                    when (ev.kind) {
                        "sub" -> {
                            val sub = subscriptions.firstOrNull { it.id == ev.idOrKey }
                            if (sub != null) {
                                repo.setActiveSubscriptionId(sub.id)
                                activeSubId = sub.id
                                activeRepoEntry = null
                                loadSubscription(sub, preferFirstSite = true)
                                Toast.makeText(context, "已切换订阅源：${sub.name}", Toast.LENGTH_SHORT).show()
                            }
                        }
                        "repo" -> {
                            val r = parsedConfig?.repos?.firstOrNull { it.url == ev.idOrKey }
                            val sub = subscriptions.firstOrNull { it.id == activeSubId } ?: subscriptions.firstOrNull()
                            if (r != null && sub != null) {
                                loadSubscription(sub, r, preferFirstSite = true)
                                Toast.makeText(context, "已切换线路：${r.name}", Toast.LENGTH_SHORT).show()
                            }
                        }
                        "site" -> {
                            val st = parsedConfig?.sites?.firstOrNull { it.key == ev.idOrKey }
                            if (st != null) {
                                selectAndLoadSite(st)
                                Toast.makeText(context, "已切换站点：${st.name}", Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                }
                is LanPushEvent.UpdatePlayerSettings -> {
                    val updated = playerPrefs.copy(
                        skipIntroSec = ev.skipIntroSec,
                        skipOutroSec = ev.skipOutroSec,
                        autoPlayNext = ev.autoPlayNext,
                        preferSoftwareDecoder = ev.preferSoftwareDecoder
                    )
                    playerPrefs = updated
                    TvBoxPlayerPreferences.saveForShow(context, selectedDetail?.item?.vodName.orEmpty(), updated)
                    Toast.makeText(context, "已同步手机端播放设置", Toast.LENGTH_SHORT).show()
                }
                is LanPushEvent.EditSubscription -> {
                    repo.updateSubscription(ev.id, ev.name, ev.url)
                    subscriptions = repo.getSubscriptions()
                    LanPushServer.currentSubscriptions = subscriptions
                    val updatedSub = subscriptions.firstOrNull { it.id == ev.id }
                    if (updatedSub != null && ev.id == activeSubId) {
                        loadSubscription(updatedSub, preferFirstSite = true)
                    }
                    Toast.makeText(context, "已更新订阅源：${ev.name.ifBlank { updatedSub?.name.orEmpty() }}", Toast.LENGTH_SHORT).show()
                }
                is LanPushEvent.DeleteSubscription -> {
                    repo.deleteSubscription(ev.id)
                    subscriptions = repo.getSubscriptions()
                    LanPushServer.currentSubscriptions = subscriptions
                    if (activeSubId == ev.id) {
                        val fallbackSub = subscriptions.firstOrNull()
                        if (fallbackSub != null) {
                            activeSubId = fallbackSub.id
                            activeRepoEntry = null
                            loadSubscription(fallbackSub, preferFirstSite = true)
                        }
                    }
                    Toast.makeText(context, "已删除订阅源", Toast.LENGTH_SHORT).show()
                }
                is LanPushEvent.UpdateDanmakuOffset -> {
                    val nextOffset = if (ev.isDelta) {
                        (danmakuSettings.offsetSec + ev.offsetSec).coerceIn(-210f, 210f)
                    } else {
                        ev.offsetSec.coerceIn(-210f, 210f)
                    }
                    val updated = danmakuSettings.copy(offsetSec = nextOffset)
                    danmakuSettings = updated
                    val curTitle = selectedDetail?.item?.vodName.orEmpty()
                    if (curTitle.isNotBlank()) {
                        danmakuMgr.saveSeriesOffsetSec(curTitle, nextOffset)
                    }
                    Toast.makeText(context, "弹幕偏移已调至 ${if (nextOffset > 0f) "+" else ""}${nextOffset.toInt()}s", Toast.LENGTH_SHORT).show()
                }
                is LanPushEvent.OpenListConfig -> {
                    val normUrl = com.jaben.jtv.data.OpenListClient.normalizeServerUrl(ev.serverUrl)
                    val cleanUser = ev.username.trim()
                    val existing = com.jaben.jtv.data.OpenListClient.loadAccounts(context).firstOrNull {
                        it.serverUrl.equals(normUrl, ignoreCase = true) &&
                            it.username.equals(cleanUser, ignoreCase = true)
                    }
                    val finalPass = ev.password.ifBlank { existing?.password.orEmpty() }
                    val updated = com.jaben.jtv.data.OpenListCredentials(
                        id = existing?.id.orEmpty(),
                        alias = ev.alias.trim().ifBlank { existing?.alias.orEmpty() },
                        serverUrl = com.jaben.jtv.data.OpenListClient.normalizeServerUrl(ev.serverUrl),
                        username = ev.username.trim(),
                        password = finalPass,
                        token = ""
                    )
                    val saved = com.jaben.jtv.data.OpenListClient.upsertAccount(context, updated)
                    openListCreds = saved
                    selectedDetail = null
                    isFullscreen = false
                    isSearchPage = false
                    homeTab = 0
                    isOpenListPage = true
                    openListAutoLoginTrigger++
                    Toast.makeText(context, "已收到 OpenList 登录信息，正在验证…", Toast.LENGTH_SHORT).show()
                }
                is LanPushEvent.ResumeWatchHistory -> {
                    isSearchPage = false
                    isFullscreen = true
                    openVodItem(
                        VodItem(
                            vodId = ev.vodId,
                            vodName = ev.vodName,
                            vodPic = "",
                            vodRemarks = "",
                            vodYear = "",
                            vodArea = "",
                            vodActor = "",
                            vodDirector = "",
                            vodContent = "",
                            typeName = "",
                            siteKey = ev.siteKey,
                            siteName = "",
                            siteApi = ev.siteApi
                        ),
                        resumeLine = 0,
                        resumeEp = ev.episodeIndex,
                        resumePosMs = ev.positionMs
                    )
                    Toast.makeText(context, "正在续播：${ev.vodName}", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    BackHandler(enabled = true) {
        when {
            pendingUpdateInfo != null -> pendingUpdateInfo = null
            showAppSettingsDialog -> showAppSettingsDialog = false
            showSkipSettingsDialog -> showSkipSettingsDialog = false
            showFullscreenSourcePicker -> showFullscreenSourcePicker = false
            isFullscreen -> {
                if (showFullscreenEpisodePicker) {
                    showFullscreenEpisodePicker = false
                } else if (showFullscreenSourcePicker) {
                    showFullscreenSourcePicker = false
                } else {
                    isFullscreen = false
                }
            }
            selectedDetail != null -> exitDetailPlayer()
            isSearchPage -> {
                if (isShowingSearchResults) {
                    searchQuery = ""
                    isShowingSearchResults = false
                } else {
                    isSearchPage = false
                }
            }
            homeTab == 1 -> homeTab = 0
            else -> {
                val now = System.currentTimeMillis()
                if (now - lastBackPressMs <= 2000L) {
                    onExitApp()
                } else {
                    lastBackPressMs = now
                    Toast.makeText(context, "再按一次退出 JTV", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    // 隐藏式 WebView 视频嗅探器
    if (sniffingWebUrl != null) {
        val targetSniff = sniffingWebUrl!!
        Box(modifier = Modifier.size(1.dp).clipToBounds()) {
            AndroidView(
                factory = { ctx ->
                    WebView(ctx).apply {
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        settings.mediaPlaybackRequiresUserGesture = false
                        settings.mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                        webViewClient = object : WebViewClient() {
                            override fun shouldInterceptRequest(view: WebView?, request: WebResourceRequest?): WebResourceResponse? {
                                val u = request?.url?.toString().orEmpty()
                                val lower = u.lowercase(Locale.ROOT)
                                val cleanPath = lower.substringBefore('?').substringBefore('#')
                                val isMediaPath = cleanPath.endsWith(".m3u8") || cleanPath.endsWith(".mp4") || cleanPath.endsWith(".flv") ||
                                    lower.contains("/m3u8") || lower.contains(".m3u8?")
                                val isNoise = cleanPath.endsWith(".jpg") || cleanPath.endsWith(".png") || cleanPath.endsWith(".js") ||
                                    cleanPath.endsWith(".css") || lower.contains("tongji") || lower.contains("analytics")
                                if (isMediaPath && !isNoise && (lower.startsWith("http://") || lower.startsWith("https://"))) {
                                    val wvHeaders = buildMap {
                                        put("Referer", targetSniff)
                                        val ck = runCatching { android.webkit.CookieManager.getInstance().getCookie(u) }.getOrNull().orEmpty()
                                        if (ck.isNotBlank()) put("Cookie", ck)
                                        request?.requestHeaders?.forEach { (k, v) ->
                                            if (k.isNotBlank() && v.isNotBlank()) put(k, v)
                                        }
                                    }
                                    post {
                                        if (sniffingWebUrl == targetSniff) {
                                            tvBoxActivePlayHeaders.set(wvHeaders)
                                            sniffingWebUrl = null
                                            resolvedStreamUrl = u
                                        }
                                    }
                                }
                                return super.shouldInterceptRequest(view, request)
                            }
                        }
                        tag = targetSniff
                        runCatching { loadUrl(targetSniff) }
                    }
                },
                update = { wv ->
                    if (wv.tag != targetSniff) {
                        wv.tag = targetSniff
                        runCatching { wv.loadUrl(targetSniff) }
                    }
                },
                onRelease = { wv ->
                    runCatching {
                        wv.stopLoading()
                        wv.destroy()
                    }
                }
            )
        }
    }

    val activeSub = subscriptions.firstOrNull { it.id == activeSubId } ?: subscriptions.first()

    val sharedDetailPlayer = remember {
        androidx.compose.runtime.movableContentOf<Boolean> { fsMode ->
            val d = selectedDetail
            if (d != null) {
                TvBoxPlayerSection(
                    exoPlayer = activeExoPlayer,
                    streamUrl = resolvedStreamUrl,
                    episodeKey = "${d.item.siteKey}|${d.item.vodId}|$currentLineIndex|$currentEpisodeIndex",
                    isSniffing = sniffingWebUrl != null,
                    initialSeekMs = initialSeekMs,
                    title = "${d.item.vodName} · ${d.playLines.getOrNull(currentLineIndex)?.episodes?.getOrNull(currentEpisodeIndex)?.name.orEmpty()}",
                    lanUrl = lanUrl,
                    isFullscreen = fsMode,
                    userPaused = userPaused,
                    onUserPausedChange = { userPaused = it },
                    forceNativePlayer = useNativeForUrl,
                    onNativePlayerActivated = { useNativeForUrl = true },
                    danmakuComments = danmakuComments,
                    danmakuSettings = danmakuSettings,
                    danmakuLabel = danmakuLabel,
                    isLoadingDanmaku = isLoadingDanmaku,
                    onToggleFullscreen = { isFullscreen = !fsMode },
                    onToggleDanmaku = {
                        val updated = danmakuSettings.copy(enabled = !danmakuSettings.enabled)
                        danmakuSettings = updated
                        danmakuMgr.saveSettings(updated)
                    },
                    subtitleCues = subtitleCues,
                    subtitleSettings = subtitleSettings,
                    onOpenSubtitleSearch = { showSubtitleSearchDialog = true },
                    onOpenSubtitleSettings = { showSubtitleSettingsDialog = true },
                    onOpenDanmakuSearch = { showDanmakuSearchDialog = true },
                    onOpenDanmakuStyle = { showDanmakuStyleDialog = true },
                    onOpenSourcePicker = {
                        if (fsMode) {
                            showFullscreenEpisodePicker = false
                            openFullscreenSourcePicker(d)
                        } else {
                            if (showFullscreenSourcePicker) showFullscreenSourcePicker = false
                            else openFullscreenSourcePicker(d)
                        }
                    },
                    onOpenEpisodePicker = if (fsMode) {
                        {
                            showFullscreenSourcePicker = false
                            showFullscreenEpisodePicker = !showFullscreenEpisodePicker
                        }
                    } else null,
                    onOpenDownloadDialog = { openEpisodeDownload() },
                    onOpenDownloader = { showDownloadsDialog = true },
                    onProbingStreamChange = { isProbingStream = it },
                    onSniffFallback = { badUrl ->
                        val parsePrefix = parsedConfig?.parses?.firstOrNull { it.type == 0 || it.type == 1 }?.url
                            ?: activeSite?.playUrl?.takeIf { it.isNotBlank() }
                        val candidateSniff = if (!parsePrefix.isNullOrBlank() && !badUrl.startsWith(parsePrefix)) "$parsePrefix$badUrl" else badUrl
                        if (candidateSniff.startsWith("http://", ignoreCase = true) || candidateSniff.startsWith("https://", ignoreCase = true)) {
                            runCatching {
                                sharedExoPlayer.stop()
                                sharedExoPlayer.clearMediaItems()
                            }
                            resolvedStreamUrl = ""
                            sniffingWebUrl = candidateSniff
                        }
                    },
                    onLocalErrorFallback = {
                        val curDetail = selectedDetail
                        if (curDetail != null && curDetail.playLines.size > 1) {
                            val targetLine = (1 until curDetail.playLines.size).firstOrNull { li ->
                                val epUrl = curDetail.playLines[li].episodes.getOrNull(currentEpisodeIndex)?.url.orEmpty()
                                isDirectMediaUrl(epUrl)
                            } ?: 1
                            android.widget.Toast.makeText(context, "本地文件格式异常，已自动切换在线播放", android.widget.Toast.LENGTH_SHORT).show()
                            playEpisode(curDetail, targetLine, currentEpisodeIndex, 0L)
                        } else {
                            android.widget.Toast.makeText(context, "本地文件索引异常，请删除后重新下载", android.widget.Toast.LENGTH_LONG).show()
                        }
                    },
                    suppressRootFocus = showFullscreenEpisodePicker || showFullscreenSourcePicker,
                    playerPrefs = playerPrefs,
                    onUpdatePlayerPrefs = { updated ->
                        playerPrefs = updated
                        TvBoxPlayerPreferences.saveForShow(context, d.item.vodName, updated)
                    },
                    onOpenSkipSettings = { showSkipSettingsDialog = true },
                    onNextEpisode = {
                        val eps = d.playLines.getOrNull(currentLineIndex)?.episodes.orEmpty()
                        if (currentEpisodeIndex + 1 < eps.size) {
                            playEpisode(d, currentLineIndex, currentEpisodeIndex + 1, 0L)
                        }
                    },
                    onPositionUpdate = { cbEpKey, pos, durMs ->
                        val activeEpKey = "${d.item.siteKey}|${d.item.vodId}|$currentLineIndex|$currentEpisodeIndex"
                        if (cbEpKey == activeEpKey) {
                            val lineIdxSnap = currentLineIndex
                            val epIdxSnap = currentEpisodeIndex
                            val ep = d.playLines.getOrNull(lineIdxSnap)?.episodes?.getOrNull(epIdxSnap)
                            val isNearEnd = durMs > 60_000L && pos >= durMs - 20_000L
                            if (pos <= 0L || isNearEnd) {
                                initialSeekMs = 0L
                                justClearedEpKey = activeEpKey
                                if (ep != null) {
                                    val vodNameSnap = d.item.vodName
                                    val epNameSnap = ep.name
                                    scope.launch(Dispatchers.IO) {
                                        repo.clearEpisodeProgress(vodNameSnap, epNameSnap, epIdxSnap)
                                    }
                                }
                            } else {
                                if (justClearedEpKey == activeEpKey) justClearedEpKey = ""
                                initialSeekMs = pos
                                if (ep != null && pos > 3000L) {
                                    val itemSnap = d.item
                                    val epNameSnap = ep.name
                                    val nowMs = System.currentTimeMillis()
                                    // 周期性断点与历史落盘放到 IO 线程执行，避免主线程 fsync 与全屏重组导致播放周期性卡顿
                                    scope.launch(Dispatchers.IO) {
                                        repo.saveEpisodeProgress(itemSnap.vodName, epNameSnap, epIdxSnap, pos, durMs)
                                        repo.saveWatchHistory(
                                            TvBoxWatchHistory(
                                                siteKey = itemSnap.siteKey,
                                                siteName = itemSnap.siteName,
                                                vodId = itemSnap.vodId,
                                                vodName = itemSnap.vodName,
                                                vodPic = itemSnap.vodPic,
                                                episodeName = epNameSnap,
                                                lineIndex = lineIdxSnap,
                                                episodeIndex = epIdxSnap,
                                                positionMs = pos,
                                                updatedAtMs = nowMs
                                            )
                                        )
                                    }
                                }
                            }
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }

    if (isFullscreen && selectedDetail != null) {
        val detail = selectedDetail!!
        Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
            sharedDetailPlayer(true)
            if (showFullscreenEpisodePicker) {
                BackHandler(enabled = true) { showFullscreenEpisodePicker = false }
                val fsEpisodes = detail.playLines.getOrNull(currentLineIndex)?.episodes.orEmpty()
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.25f))
                        .onPreviewKeyEvent { ev ->
                            val code = ev.nativeKeyEvent.keyCode
                            if (code == android.view.KeyEvent.KEYCODE_BACK || code == android.view.KeyEvent.KEYCODE_ESCAPE) {
                                if (ev.type == KeyEventType.KeyUp) {
                                    showFullscreenEpisodePicker = false
                                }
                                true
                            } else false
                        }
                        .pointerInput(Unit) {
                            detectTapGestures { showFullscreenEpisodePicker = false }
                        }
                ) {
                    Surface(
                        color = Color(0xC2383A40),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .padding(end = 16.dp, top = 16.dp, bottom = 16.dp)
                            .fillMaxWidth(0.50f)
                            .fillMaxHeight()
                            .pointerInput(Unit) {
                                detectTapGestures { /* 阻止点击穿透到遮罩层，但不抢夺 TV 焦点 */ }
                            }
                    ) {
                        Column(
                            modifier = Modifier.fillMaxSize().padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "选集（共 ${fsEpisodes.size} 集）",
                                    color = Color.White,
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(
                                    onClick = { showFullscreenEpisodePicker = false },
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Icon(Icons.Rounded.Close, contentDescription = "关闭", tint = Color.White, modifier = Modifier.size(18.dp))
                                }
                            }
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .verticalScroll(rememberScrollState()),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                TvBoxCollapsibleEpisodeGrid(
                                    episodes = fsEpisodes,
                                    currentEpisodeIndex = currentEpisodeIndex,
                                    darkOverlay = true,
                                    autoFocusCurrent = true,
                                    onSelectEpisode = { eIdx ->
                                        showFullscreenEpisodePicker = false
                                        playEpisode(detail, currentLineIndex, eIdx, 0L)
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    } else {
        var topQrBmp by remember(lanUrl) { mutableStateOf<Bitmap?>(null) }
        var showTopQrDialog by remember { mutableStateOf(false) }
        val activeQrUrl = if (isOpenListPage && lanUrl.isNotBlank()) "$lanUrl/?tab=openlist" else lanUrl
        LaunchedEffect(activeQrUrl) {
            if (activeQrUrl.isNotBlank()) {
                topQrBmp = withContext(Dispatchers.Default) {
                    QrCodeHelper.generateStyledQrBitmap(
                        content = activeQrUrl,
                        sizePx = 420,
                        fgColor = android.graphics.Color.BLACK,
                        bgColor = android.graphics.Color.WHITE,
                        marginModules = 1,
                        paddingFraction = 0.015f
                    )
                }
            }
        }
        val isLiquidTheme = com.jaben.jtv.ui.components.TvIsLiquidGlass
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(TvBgColor)
                .then(
                    if (isLiquidTheme) {
                        Modifier.drawBehind {
                            val orbCenter = androidx.compose.ui.geometry.Offset(size.width * 0.25f, size.height * 0.18f)
                            val orbRadius = (size.maxDimension * 0.46f).coerceAtLeast(420f)
                            val isDarkThemeNow = com.jaben.jtv.ui.components.TvIsDarkTheme
                            // 1. 静态大气折射底光（让半透明玻璃卡片能透出层次感）
                            drawRect(
                                brush = Brush.linearGradient(
                                    colors = if (isDarkThemeNow) {
                                        listOf(Color(0xFF1A2230), Color(0xFF090B0F), Color(0xFF151B26))
                                    } else {
                                        listOf(Color(0xFFE2E8F2), Color(0xFFF6F8FC), Color(0xFFDCE4F0))
                                    }
                                )
                            )
                            // 2. 跟随焦点的液态光心（黏连弹性游走）
                            val primaryOrb = if (isDarkThemeNow) {
                                Color.White.copy(alpha = 0.20f)
                            } else {
                                Color.White.copy(alpha = 0.92f)
                            }
                            val secondaryOrb = if (isDarkThemeNow) {
                                Color(0xFF94A3B8).copy(alpha = 0.14f)
                            } else {
                                Color(0xFF94A3B8).copy(alpha = 0.24f)
                            }
                            drawCircle(
                                brush = Brush.radialGradient(
                                    colors = listOf(primaryOrb, secondaryOrb, Color.Transparent),
                                    center = orbCenter,
                                    radius = orbRadius
                                ),
                                radius = orbRadius,
                                center = orbCenter
                            )
                        }
                    } else Modifier
                )
        ) {
        Scaffold(
            containerColor = if (isLiquidTheme) Color.Transparent else TvBgColor,
            topBar = {
                var showTopRepoMenu by remember { mutableStateOf(false) }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(TvBgColor)
                        .padding(
                            start = 20.dp,
                            end = if (lanUrl.isNotBlank()) 114.dp else 20.dp,
                            top = 10.dp,
                            bottom = 10.dp
                        ),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // 品牌与当前源选择
                    Box {
                        TvFocusCard(
                            onClick = {
                                if (selectedDetail != null) exitDetailPlayer()
                                else showTopRepoMenu = true
                            },
                            shape = RoundedCornerShape(50),
                            modifier = Modifier.onPreviewKeyEvent { ev ->
                                if (ev.type == KeyEventType.KeyDown &&
                                    ev.nativeKeyEvent.keyCode == android.view.KeyEvent.KEYCODE_DPAD_DOWN &&
                                    selectedDetail == null && !isSearchPage && !isOpenListPage
                                ) {
                                    focusCategoryButton(doubanCategoryId)
                                    true
                                } else false
                            }
                        ) { _ ->
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                TvSingleLineText(
                                    text = "JTV",
                                    color = TvFocusBorderColor,
                                    fontSize = 24.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                                TvSingleLineText(
                                    text = if (selectedDetail != null) {
                                        selectedDetail!!.item.vodName
                                    } else {
                                        activeRepoEntry?.let { "${activeSub.name}·${it.name}" } ?: activeSub.name
                                    },
                                    color = TvTextPrimary,
                                    fontSize = 17.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = if (selectedDetail != null) Modifier.widthIn(max = 260.dp) else Modifier
                                )
                                if (selectedDetail == null) {
                                    Icon(
                                        Icons.Rounded.ArrowDropDown,
                                        contentDescription = null,
                                        tint = TvFocusBorderColor,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                        if (selectedDetail == null) {
                            DropdownMenu(
                                expanded = showTopRepoMenu,
                                onDismissRequest = { showTopRepoMenu = false }
                            ) {
                                val reposList = parsedConfig?.repos.orEmpty()
                                if (reposList.isNotEmpty()) {
                                    reposList.forEach { r ->
                                        DropdownMenuItem(
                                            text = {
                                                TvSingleLineText(
                                                    text = r.name,
                                                    fontWeight = if (activeRepoEntry?.url == r.url) FontWeight.Bold else FontWeight.Normal
                                                )
                                            },
                                            onClick = {
                                                showTopRepoMenu = false
                                                loadSubscription(activeSub, r, preferFirstSite = true)
                                            }
                                        )
                                    }
                                    HorizontalDivider()
                                }
                                subscriptions.forEach { s ->
                                    DropdownMenuItem(
                                        text = {
                                            TvSingleLineText(
                                                text = s.name,
                                                fontWeight = if (s.id == activeSubId) FontWeight.Bold else FontWeight.Normal
                                            )
                                        },
                                        onClick = {
                                            showTopRepoMenu = false
                                            repo.setActiveSubscriptionId(s.id)
                                            activeSubId = s.id
                                            activeRepoEntry = null
                                            loadSubscription(s, preferFirstSite = true)
                                        }
                                    )
                                }
                            }
                        }
                    }

                    if (selectedDetail != null) {
                        TvActionButton(
                            text = "返回列表",
                            icon = Icons.AutoMirrored.Rounded.ArrowBack,
                            fontSize = 17.5.sp,
                            onClick = { exitDetailPlayer() }
                        )
                    } else {
                        TvActionButton(
                            text = "搜片",
                            icon = Icons.Rounded.Search,
                            selected = isSearchPage,
                            fontSize = 17.5.sp,
                            focusRequester = searchTabBtnFocus,
                            onClick = {
                                homeTab = 0
                                isOpenListPage = false
                                isSearchPage = true
                            },
                            modifier = Modifier.onPreviewKeyEvent { ev ->
                                if (ev.type == KeyEventType.KeyDown &&
                                    ev.nativeKeyEvent.keyCode == android.view.KeyEvent.KEYCODE_DPAD_DOWN &&
                                    selectedDetail == null && !isSearchPage && !isOpenListPage
                                ) {
                                    focusCategoryButton(doubanCategoryId)
                                    true
                                } else false
                            }
                        )
                        TvActionButton(
                            text = "网盘资源",
                            icon = Icons.Rounded.Cloud,
                            selected = isOpenListPage,
                            fontSize = 17.5.sp,
                            focusRequester = openListBtnFocus,
                            onClick = {
                                openListPageMode = "hub"
                                openListCurrentPath = "/"
                                openListLastAccountId = ""
                                homeTab = 0
                                isSearchPage = false
                                isOpenListPage = true
                            },
                            modifier = Modifier.onPreviewKeyEvent { ev ->
                                if (ev.type == KeyEventType.KeyDown &&
                                    ev.nativeKeyEvent.keyCode == android.view.KeyEvent.KEYCODE_DPAD_DOWN &&
                                    selectedDetail == null && !isSearchPage
                                ) {
                                    if (isOpenListPage && openListPageMode == "hub") {
                                        if (runCatching { openListHubFirstFocus.requestFocus() }.isSuccess) return@onPreviewKeyEvent true
                                    } else if (!isOpenListPage) {
                                        focusCategoryButton(doubanCategoryId)
                                        return@onPreviewKeyEvent true
                                    }
                                }
                                false
                            }
                        )
                    }


                    TvFocusCard(
                        onClick = {
                            pendingRestoreFocus = organizeBtnFocus
                            if (!organizeState.isRunning && !organizeState.hasRun) {
                                repo.startOrganizeAllSources()
                            }
                            showOrganizeDialog = true
                        },
                        focusRequester = organizeBtnFocus,
                        shape = RoundedCornerShape(50),
                        containerColor = if (organizeState.isRunning) TvSurfaceSelected.copy(alpha = 0.25f) else TvSurfaceDark,
                        modifier = Modifier.onPreviewKeyEvent { ev ->
                            if (ev.type == KeyEventType.KeyDown &&
                                ev.nativeKeyEvent.keyCode == android.view.KeyEvent.KEYCODE_DPAD_DOWN &&
                                selectedDetail == null && !isSearchPage
                            ) {
                                focusCategoryButton(doubanCategoryId)
                                true
                            } else false
                        }
                    ) { isFocused ->
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (organizeState.isRunning) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = if (isFocused) TvFocusBorderColor else TvTextPrimary
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.Sync,
                                    contentDescription = null,
                                    tint = if (isFocused) TvFocusBorderColor else TvTextPrimary.copy(alpha = 0.9f),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            TvSingleLineText(
                                text = if (organizeState.isRunning) "刷新中" else "刷新订阅源",
                                color = if (isFocused) (if (TvThemeManager.activePreset.isDark) Color.White else TvTextPrimary) else TvTextPrimary.copy(alpha = 0.9f),
                                fontSize = 17.5.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                    TvActionButton(
                        text = "源配置",
                        icon = Icons.Rounded.Tune,
                        fontSize = 17.5.sp,
                        focusRequester = sourceConfigBtnFocus,
                        onClick = {
                            pendingRestoreFocus = sourceConfigBtnFocus
                            showSettingsDialog = true
                        },
                        modifier = Modifier.onPreviewKeyEvent { ev ->
                            if (ev.type == KeyEventType.KeyDown &&
                                ev.nativeKeyEvent.keyCode == android.view.KeyEvent.KEYCODE_DPAD_DOWN &&
                                selectedDetail == null && !isSearchPage
                            ) {
                                focusCategoryButton(doubanCategoryId)
                                true
                            } else false
                        }
                    )
                    TvActionButton(
                        text = "设置",
                        icon = Icons.Rounded.Settings,
                        fontSize = 17.5.sp,
                        focusRequester = appSettingsBtnFocus,
                        onClick = {
                            pendingRestoreFocus = appSettingsBtnFocus
                            showAppSettingsDialog = true
                        },
                        modifier = Modifier.onPreviewKeyEvent { ev ->
                            if (ev.type == KeyEventType.KeyDown &&
                                ev.nativeKeyEvent.keyCode == android.view.KeyEvent.KEYCODE_DPAD_DOWN &&
                                selectedDetail == null && !isSearchPage
                            ) {
                                focusCategoryButton(doubanCategoryId)
                                true
                            } else false
                        }
                    )

                    Spacer(Modifier.weight(1f))

                    val anyTopDialogOpen = showHistoryDialog || showSettingsDialog || showOrganizeDialog || showCloudDriveFallbackDialog || showAppSettingsDialog || showTopQrDialog || showSkipSettingsDialog || (pendingUpdateInfo != null)
                    LaunchedEffect(anyTopDialogOpen) {
                        if (!anyTopDialogOpen && pendingRestoreFocus != null) {
                            com.jaben.jtv.data.TvSoundEffectManager.suppressFor(200L)
                            kotlinx.coroutines.delay(60L)
                            runCatching { pendingRestoreFocus?.requestFocus() }
                            pendingRestoreFocus = null
                        }
                    }
                    LaunchedEffect(selectedDetail, isSearchPage, anyTopDialogOpen) {
                        if (selectedDetail == null && !isSearchPage && !anyTopDialogOpen && pendingRestoreFocus == null) {
                            if (returningFromDetail) {
                                com.jaben.jtv.data.TvSoundEffectManager.suppressFor(220L)
                                kotlinx.coroutines.delay(60L)
                                val targetKey = lastFocusedHomeVodKeyRef[0]
                                returningFromDetail = false
                                val posterReq = if (targetKey != null) homePosterKeyFocusRequesters[targetKey] else null
                                if (posterReq != null) {
                                    runCatching { posterReq.requestFocus() }
                                } else {
                                    runCatching { searchTabBtnFocus.requestFocus() }
                                }
                            }
                        }
                    }
                    if (showTopQrDialog) {
                        val closeTopQrFocus = remember { FocusRequester() }
                        LaunchedEffect(Unit) { runCatching { closeTopQrFocus.requestFocus() } }
                        val maxTopQrHeight = (LocalConfiguration.current.screenHeightDp * 0.88f).dp.coerceAtMost(520.dp)
                        Dialog(
                            onDismissRequest = { showTopQrDialog = false },
                            properties = DialogProperties(usePlatformDefaultWidth = false)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth(0.90f)
                                    .widthIn(max = 420.dp)
                                    .heightIn(max = maxTopQrHeight)
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(TvSurfaceDark)
                                    .border(1.5.dp, TvFocusBorderColor.copy(alpha = 0.65f), RoundedCornerShape(18.dp))
                                    .verticalScroll(rememberScrollState())
                                    .padding(20.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                TvSingleLineText("手机扫码遥控与配置中心", color = TvTextPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                                topQrBmp?.let { bmp ->
                                    Image(
                                        bitmap = bmp.asImageBitmap(),
                                        contentDescription = "扫码遥控推送",
                                        modifier = Modifier
                                            .size(220.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(Color.White)
                                            .padding(10.dp)
                                    )
                                }
                                TvSingleLineText(lanUrl, color = TvFocusBorderColor, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                                Text(
                                    text = "扫码打开网页后可遥控播放、切换影视源与站点、推送搜片关键词及同步跳过片头片尾设置。",
                                    color = TvTextSecondary,
                                    fontSize = 12.5.sp
                                )
                                TvActionButton(
                                    text = "关闭",
                                    icon = Icons.Rounded.Close,
                                    accent = true,
                                    focusRequester = closeTopQrFocus,
                                    onClick = { showTopQrDialog = false },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                }
            }
        ) { innerPadding ->
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                val isTablet = maxWidth >= 600.dp
                val isWideTablet = maxWidth >= 820.dp
                val videoExts = setOf("mp4", "mkv", "ts", "mov", "m4v", "avi", "flv", "webm", "wmv", "3gp", "mpg", "mpeg", "rmvb", "rm", "vob", "m3u8")
                val videoDownloads = allDownloadItems.filter { item ->
                    val ext = item.fileName.substringAfterLast('.', "").lowercase(Locale.ROOT)
                    item.subFolder == "Videos" ||
                        item.mimeType.startsWith("video/", ignoreCase = true) ||
                        ext in videoExts
                }

                if (showDownloadsDialog) {
                    androidx.compose.ui.window.Dialog(
                        onDismissRequest = { showDownloadsDialog = false },
                        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.surface,
                            tonalElevation = 6.dp,
                            modifier = Modifier
                                .fillMaxWidth(0.94f)
                                .fillMaxHeight(0.80f)
                        ) {
                            Column(modifier = Modifier.fillMaxSize()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 16.dp, end = 8.dp, top = 10.dp, bottom = 4.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = if (videoDownloads.isNotEmpty()) "下载管理 (${videoDownloads.size})" else "下载管理",
                                        fontSize = 17.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1
                                    )
                                    TextButton(onClick = { showDownloadsDialog = false }) {
                                        Text("关闭", maxLines = 1)
                                    }
                                }
                                HorizontalDivider()
                                TvBoxDownloadedTab(
                                    items = videoDownloads,
                                    danmakuMgr = danmakuMgr,
                                    danmakuVersion = danmakuCacheVersion,
                                    onDanmakuSaved = { danmakuCacheVersion++ },
                                    onPlayDownloaded = { folderTitle, folderItems, clickedIdx ->
                                        showDownloadsDialog = false
                                        openDownloadedFolder(folderTitle, folderItems, clickedIdx)
                                    },
                                    onPauseDownload = { dlItem -> dm.pauseDownload(dlItem.id) },
                                    onSwitchDownloadSource = { dlItem -> scope.launch { autoSwitchDownloadSource(dlItem, isManual = true) } },
                                    onSearchCacheMore = { fName, fItems -> prepareCacheMoreData(fName, fItems) },
                                    onStartCacheMoreDownload = { cData, eps, dlDm -> startCacheMoreDownload(cData, eps, dlDm) },
                                    onResumeDownload = { dlItem -> dm.resumeDownload(dlItem.id) },
                                    onDeleteDownloaded = { dlItem, deleteLocalFile ->
                                        if (deleteLocalFile && !dlItem.savedUri.isNullOrBlank()) {
                                            runCatching {
                                                val u = android.net.Uri.parse(dlItem.savedUri)
                                                if (u.scheme == "file" && u.path != null) {
                                                    val tf = File(u.path!!)
                                                    val pDir = tf.parentFile
                                                    tf.delete()
                                                    if (pDir != null && pDir.isDirectory &&
                                                        (pDir.absolutePath.contains("/TvBoxVideos/") || pDir.absolutePath.contains("/Videos/")) &&
                                                        pDir.listFiles().isNullOrEmpty()
                                                    ) {
                                                        pDir.delete()
                                                    }
                                                } else if (u.scheme == "content") {
                                                    context.contentResolver.delete(u, null, null)
                                                }
                                            }
                                            danmakuMgr.deleteLocalDanmaku(dlItem.fileName)
                                        }
                                        dm.removeRecord(dlItem.id)
                                    },
                                    onOpenDownloader = {
                                        showDownloadsDialog = false
                                        showDownloadsDialog = true
                                    },
                                    modifier = Modifier.weight(1f).fillMaxWidth()
                                )
                            }
                        }
                    }
                }

                if (selectedDetail != null) {
                    val detail = selectedDetail!!
                    val playerFocusReq = remember { FocusRequester() }
                    LaunchedEffect(detail.item.vodId) {
                        runCatching { playerFocusReq.requestFocus() }
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 22.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // 上半区：左侧小窗播放画面（紧凑高度，把下半区大面积留给线路与选集）
                        val currentEpFocusReq = remember { FocusRequester() }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            var isPlayerFocused by remember { mutableStateOf(false) }
                            Box(
                                modifier = Modifier
                                    .height(194.dp)
                                    .aspectRatio(16f / 9f)
                                    .clip(RoundedCornerShape(16.dp))
                                    .border(
                                        width = if (isPlayerFocused) 3.dp else 1.dp,
                                        color = if (isPlayerFocused) TvFocusBorderColor else Color.White.copy(alpha = 0.12f),
                                        shape = RoundedCornerShape(16.dp)
                                    )
                                    .focusRequester(playerFocusReq)
                                    .onFocusChanged { isPlayerFocused = it.isFocused }
                                    .onPreviewKeyEvent { ev ->
                                        if (ev.type == KeyEventType.KeyUp && isDpadConfirmKey(ev.nativeKeyEvent.keyCode)) {
                                            isFullscreen = true
                                            true
                                        } else if (ev.type == KeyEventType.KeyDown && ev.nativeKeyEvent.keyCode == android.view.KeyEvent.KEYCODE_DPAD_DOWN) {
                                            runCatching { currentEpFocusReq.requestFocus() }.isSuccess
                                        } else false
                                    }
                                    .clickable { isFullscreen = true }
                            ) {
                                    sharedDetailPlayer(false)
                                    Box(
                                        modifier = Modifier
                                            .matchParentSize()
                                            .clickable(
                                                interactionSource = remember { MutableInteractionSource() },
                                                indication = null
                                            ) { isFullscreen = true }
                                    )
                                    if (isPlayerFocused) {
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .padding(10.dp)
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(Color.Black.copy(alpha = 0.76f))
                                                .border(
                                                    1.dp,
                                                    if (TvIsDarkTheme) TvFocusBorderColor else Color.White.copy(alpha = 0.65f),
                                                    RoundedCornerShape(8.dp)
                                                )
                                                .padding(horizontal = 10.dp, vertical = 4.dp)
                                        ) {
                                            TvSingleLineText(
                                                text = "按确认键全屏播放",
                                                color = Color.White,
                                                fontSize = 14.sp,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        }
                                }
                            }

                            // 右侧：紧凑型影片介绍与快捷操作按钮
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = if (lanUrl.isNotBlank()) 112.dp else 0.dp),
                                verticalArrangement = Arrangement.spacedBy(7.dp)
                            ) {
                                TvBoxVodMetaCard(detail = detail)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    TvActionButton(
                                        text = "全屏播放",
                                        icon = Icons.Rounded.Fullscreen,
                                        accent = true,
                                        fontSize = 15.sp,
                                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                                        onClick = { isFullscreen = true }
                                    )
                                    if (detail.item.siteKey != "__local__" && detail.item.siteKey != "__openlist__") {
                                        TvActionButton(
                                            text = "换源",
                                            icon = Icons.Rounded.SwapHoriz,
                                            fontSize = 15.sp,
                                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                                            onClick = { openFullscreenSourcePicker(detail) }
                                        )
                                    }
                                    TvActionButton(
                                        text = if (danmakuSettings.enabled) "弹幕开" else "弹幕关",
                                        icon = Icons.Rounded.Subtitles,
                                        selected = danmakuSettings.enabled,
                                        fontSize = 15.sp,
                                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                                        onClick = {
                                            val updated = danmakuSettings.copy(enabled = !danmakuSettings.enabled)
                                            danmakuSettings = updated
                                            danmakuMgr.saveSettings(updated)
                                        }
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    TvActionButton(
                                        text = "搜弹幕",
                                        icon = Icons.Rounded.Search,
                                        fontSize = 15.sp,
                                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                                        onClick = { showDanmakuSearchDialog = true }
                                    )
                                    TvActionButton(
                                        text = "片头片尾",
                                        icon = Icons.Rounded.Tune,
                                        fontSize = 15.sp,
                                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                                        onClick = { showSkipSettingsDialog = true }
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    TvActionButton(
                                        text = if (currentSubtitleName.isNotBlank()) "字幕·已载" else "搜字幕",
                                        icon = Icons.Rounded.Subtitles,
                                        selected = currentSubtitleName.isNotBlank(),
                                        fontSize = 15.sp,
                                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                                        onClick = { showSubtitleSearchDialog = true }
                                    )
                                    TvActionButton(
                                        text = "字幕设置",
                                        icon = Icons.Rounded.Settings,
                                        fontSize = 15.sp,
                                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                                        onClick = { showSubtitleSettingsDialog = true }
                                    )
                                }
                            }
                        }

                        // 下半区：播放线路与剧集列表放在画面下方
                        TvBoxEpisodeSelectorPane(
                            detail = detail,
                            currentLineIndex = currentLineIndex,
                            currentEpisodeIndex = currentEpisodeIndex,
                            currentEpisodeFocusRequester = currentEpFocusReq,
                            onSelectLine = { lIdx ->
                                currentLineIndex = lIdx
                                playEpisode(detail, lIdx, 0, 0L)
                            },
                            onSelectEpisode = { eIdx ->
                                if (eIdx == currentEpisodeIndex) {
                                    isFullscreen = true
                                } else {
                                    playEpisode(detail, currentLineIndex, eIdx, 0L)
                                    Toast.makeText(context, "再次点击OK键以全屏播放", Toast.LENGTH_SHORT).show()
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                        )
                    }
                } else {
                    // TV 浏览主界面：左侧站点栏 + 右侧上方横向分类条 + 5列海报网格
                    Column(modifier = Modifier.fillMaxSize()) {
                        if (isOpenListPage) {
                            OpenListPane(
                                credentials = openListCreds,
                                autoLoginTrigger = openListAutoLoginTrigger,
                                initialPageMode = openListPageMode,
                                initialAccountId = openListLastAccountId,
                                initialPath = openListCurrentPath,
                                initialFocusedPathMap = openListFocusedPathMap,
                                onFocusItemInDir = { dirPath, itemPath ->
                                    openListFocusedPathMap = openListFocusedPathMap + (dirPath to itemPath)
                                },
                                onNavStateChange = { mode, accId, path ->
                                    openListPageMode = mode
                                    if (accId.isNotBlank()) openListLastAccountId = accId
                                    openListCurrentPath = path.ifBlank { "/" }
                                },
                                onCredentialsChange = { openListCreds = it },
                                onPlayVideo = { folderPath, folderItems, target ->
                                    OpenListThumbThrottle.isVideoPlaybackActive = true
                                    OpenListLastWatchedStore.save(context, openListLastAccountId, openListCreds.serverUrl, target.path)
                                    val videoList = folderItems.filter { it.isVideo }.ifEmpty { listOf(target) }
                                    val startIdx = videoList.indexOfFirst { it.path == target.path }.coerceAtLeast(0)
                                    val episodes = videoList.map { v ->
                                        VodEpisode(name = v.name, url = v.path)
                                    }
                                    val normFolderPath = folderPath.trim().replace(Regex("/+"), "/").trimEnd('/').ifBlank { "/" }
                                    val folderParts = normFolderPath.split('/').map { it.trim() }.filter { it.isNotBlank() }
                                    val seasonLike = Regex("""^(?:s\d{1,2}|season\s*\d{1,2}|第[一二三四五六七八九十\d]+[季部])$""", RegexOption.IGNORE_CASE)
                                    val folderDisplayName = folderParts.lastOrNull { !seasonLike.matches(it) }
                                        ?: folderParts.lastOrNull()
                                        ?: target.name.substringBeforeLast('.').ifBlank { target.name }
                                    val cachedPoster = OpenListPosterScraper.getCachedPoster(context, folderDisplayName, normFolderPath)
                                    val syntheticDetail = VodDetail(
                                        item = VodItem(
                                            vodId = normFolderPath,
                                            vodName = folderDisplayName,
                                            vodPic = cachedPoster.orEmpty().ifBlank { target.thumb },
                                            vodRemarks = "OpenList · ${videoList.size}集",
                                            siteKey = "__openlist__",
                                            siteName = "OpenList",
                                            siteApi = openListCreds.serverUrl,
                                            episodeCount = videoList.size
                                        ),
                                        playLines = listOf(VodPlayLine(flag = "OpenList", episodes = episodes))
                                    )
                                    selectedDetail = syntheticDetail
                                    isFullscreen = false
                                    playEpisode(syntheticDetail, 0, startIdx, 0L)
                                    scope.launch {
                                        val scraped = OpenListPosterScraper.scrapeDetail(context, folderDisplayName, normFolderPath)
                                        if (scraped != null && selectedDetail?.item?.vodId == normFolderPath) {
                                            val cur = selectedDetail!!
                                            val remarks = buildList {
                                                if (scraped.rating.isNotBlank()) add("豆瓣 ${scraped.rating}")
                                                add("OpenList · ${videoList.size}集")
                                            }.joinToString(" · ")
                                            selectedDetail = cur.copy(
                                                item = cur.item.copy(
                                                    vodPic = scraped.posterUrl.ifBlank { cur.item.vodPic },
                                                    vodYear = scraped.year.ifBlank { cur.item.vodYear },
                                                    vodArea = scraped.area.ifBlank { cur.item.vodArea },
                                                    vodActor = scraped.actor.ifBlank { cur.item.vodActor },
                                                    vodDirector = scraped.director.ifBlank { cur.item.vodDirector },
                                                    vodContent = scraped.content.ifBlank { cur.item.vodContent },
                                                    typeName = scraped.typeName.ifBlank { cur.item.typeName },
                                                    vodRemarks = remarks
                                                )
                                            )
                                            if (scraped.posterUrl.isNotBlank()) {
                                                repo.updateWatchHistoryPic("__openlist__", normFolderPath, scraped.posterUrl)
                                                watchHistory = repo.getWatchHistory()
                                            }
                                        }
                                    }
                                },
                                getEpisodePositionMs = { folderPath, epName, epIdx ->
                                    val normFolder = folderPath.trim().replace(Regex("/+"), "/").trimEnd('/').ifBlank { "/" }
                                    val parts = normFolder.split('/').map { it.trim() }.filter { it.isNotBlank() }
                                    val seasonLike = Regex("^(?:s\\d{1,2}|season\\s*\\d{1,2}|第[一二三四五六七八九十\\d]+[季部])$", RegexOption.IGNORE_CASE)
                                    val displayName = parts.lastOrNull { !seasonLike.matches(it) }
                                        ?: parts.lastOrNull()
                                        ?: epName.substringBeforeLast('.').ifBlank { epName }
                                    repo.findSavedEpisodePosition(displayName, epName, epIdx)
                                },
                                hubFirstCardFocusRequester = openListHubFirstFocus,
                                onExit = { isOpenListPage = false },
                                modifier = Modifier.fillMaxWidth().weight(1f)
                            )
                        } else if (isSearchPage) {
                            val extraHints = remember(vodItems, watchHistory, isSearchPage) {
                                (repo.getAllCachedDoubanTitles() + vodItems.map { it.vodName } + watchHistory.map { it.vodName }).distinct()
                            }
                            TvSearchPane(
                                searchQuery = searchQuery,
                                onSearchQueryChange = { searchQuery = it },
                                onTriggerSearch = { q -> performSearch(q) },
                                onBackHome = {
                                    isSearchPage = false
                                    isShowingSearchResults = false
                                },
                                searchHistory = tvSearchHistory,
                                onClearHistory = {
                                    repo.clearSearchHistory()
                                    tvSearchHistory = emptyList()
                                },
                                extraHintTitles = extraHints,
                                onFetchOnlineSuggestions = { q -> repo.fetchOnlineTitleSuggestions(q) },
                                lanUrl = lanUrl,
                                isShowingResults = isShowingSearchResults,
                                onSetShowingResults = { isShowingSearchResults = it },
                                isSearching = isSearching,
                                isProbingMetrics = isProbingMetrics,
                                activeSearchKeyword = activeSearchKeyword,
                                searchResultItems = searchResultItems,
                                selectedSiteKey = searchSelectedSiteKey,
                                onSelectSiteKey = { searchSelectedSiteKey = it },
                                searchGridState = searchGridState,
                                lastFocusedVodKey = lastFocusedSearchVodKeyRef[0],
                                onVodFocused = { lastFocusedSearchVodKeyRef[0] = it },
                                loadingVodKey = if (isLoadingDetail) loadingDetailItemKey else null,
                                onOpenVodDetail = { openVodItem(it) },
                                posterContent = { vItem, mod ->
                                    TvBoxPosterImage(
                                        url = vItem.vodPic,
                                        contentDescription = vItem.vodName,
                                        modifier = mod
                                    )
                                },
                                modifier = Modifier.weight(1f).fillMaxWidth()
                            )
                        } else {
                            var doubanWallItems by remember { mutableStateOf<List<VodItem>>(emptyList()) }
                            var isLoadingDoubanWall by remember { mutableStateOf(false) }

                            LaunchedEffect(doubanCategoryId) {
                                val cached = repo.getCachedDoubanHot(doubanCategoryId)
                                if (cached.isNotEmpty()) {
                                    doubanWallItems = cached
                                    isLoadingDoubanWall = false
                                    return@LaunchedEffect
                                }
                                kotlinx.coroutines.delay(100L)
                                isLoadingDoubanWall = true
                                val fetched = runCatching { repo.fetchDoubanHot(doubanCategoryId) }.getOrDefault(emptyList())
                                if (fetched.isNotEmpty()) {
                                    doubanWallItems = fetched
                                }
                                isLoadingDoubanWall = false
                            }

                            val displayWallItems = doubanWallItems.ifEmpty { vodItems }
                            val wallRows = remember(displayWallItems) { displayWallItems.chunked(6) }
                            val homeListState = rememberLazyListState()
                            val historyRowState = rememberLazyListState()
                            val hasHistoryRow = doubanCategoryId == "all" && watchHistory.isNotEmpty()
                            val historyFocusReqs = remember { mutableStateMapOf<Int, FocusRequester>() }
                            val wallFocusRequesters = remember { mutableStateMapOf<Pair<Int, Int>, FocusRequester>() }
                            val mainWindowFocused = androidx.compose.ui.platform.LocalWindowInfo.current.isWindowFocused
                            LaunchedEffect(pendingPostDeleteHistoryFocusIdx, watchHistory.size, mainWindowFocused, pendingDeleteHistoryItem) {
                                val targetIdx = pendingPostDeleteHistoryFocusIdx
                                if (targetIdx == -1 || !mainWindowFocused || pendingDeleteHistoryItem != null) return@LaunchedEffect
                                pendingPostDeleteHistoryFocusIdx = -1
                                kotlinx.coroutines.delay(55L)
                                if (targetIdx == -2 || watchHistory.isEmpty()) {
                                    val firstWall = wallFocusRequesters[0 to 0]
                                    if (firstWall != null) {
                                        runCatching { firstWall.requestFocus() }
                                    } else {
                                        focusCategoryButton(doubanCategoryId)
                                    }
                                } else {
                                    val safeIdx = targetIdx.coerceIn(0, watchHistory.lastIndex)
                                    val isVis = historyRowState.layoutInfo.visibleItemsInfo.any { it.index == safeIdx }
                                    if (!isVis) {
                                        runCatching { historyRowState.animateScrollToItem(safeIdx) }
                                        kotlinx.coroutines.delay(45L)
                                    }
                                    runCatching { historyFocusReqs[safeIdx]?.requestFocus() }
                                }
                            }
                            var homeScrollJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
                            fun focusHomeListTarget(listIdx: Int, movingDown: Boolean, reqProvider: () -> FocusRequester?) {
                                val info = homeListState.layoutInfo
                                val visItem = info.visibleItemsInfo.firstOrNull { it.index == listIdx }
                                val viewTop = 0
                                val viewBottom = (info.viewportEndOffset - info.afterContentPadding).coerceAtLeast(1)
                                val isFullyVisible = visItem != null && visItem.offset >= viewTop && (visItem.offset + visItem.size) <= viewBottom
                                val existingReq = reqProvider()
                                if (isFullyVisible && existingReq != null) {
                                    runCatching { existingReq.requestFocus() }
                                    return
                                }
                                homeScrollJob?.cancel()
                                if (visItem != null && existingReq != null) {
                                    // 立即移动光标，再同步快速平顺滚动到位，消除上下换行延迟卡顿
                                    runCatching { existingReq.requestFocus() }
                                    val delta = when {
                                        visItem.offset < viewTop -> (visItem.offset - viewTop).toFloat()
                                        visItem.offset + visItem.size > viewBottom -> (visItem.offset + visItem.size - viewBottom).toFloat()
                                        else -> 0f
                                    }
                                    if (kotlin.math.abs(delta) > 2f) {
                                        homeScrollJob = scope.launch {
                                            homeListState.animateScrollBy(
                                                value = delta,
                                                animationSpec = tween(durationMillis = 110, easing = FastOutSlowInEasing)
                                            )
                                        }
                                    }
                                    return
                                }
                                homeScrollJob = scope.launch {
                                    val fallbackIdx = if (movingDown) (listIdx - 1).coerceAtLeast(0) else listIdx
                                    homeListState.scrollToItem(fallbackIdx)
                                    withFrameNanos {}
                                    val afterVis = homeListState.layoutInfo.visibleItemsInfo.firstOrNull { it.index == listIdx }
                                    if (afterVis != null) {
                                        val aInfo = homeListState.layoutInfo
                                        val aBottom = (aInfo.viewportEndOffset - aInfo.afterContentPadding).coerceAtLeast(1)
                                        val aDelta = when {
                                            afterVis.offset < 0 -> afterVis.offset.toFloat()
                                            afterVis.offset + afterVis.size > aBottom -> (afterVis.offset + afterVis.size - aBottom).toFloat()
                                            else -> 0f
                                        }
                                        if (kotlin.math.abs(aDelta) > 2f) {
                                            homeListState.scrollBy(aDelta)
                                        }
                                    }
                                    withFrameNanos {}
                                    runCatching { reqProvider()?.requestFocus() }
                                }
                            }

                            Column(modifier = Modifier.weight(1f).fillMaxWidth()) {
                                // 顶部横向豆瓣热榜分类：获焦即自动切换海报墙
                                LazyRow(
                                    state = catRowState,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(end = if (lanUrl.isNotBlank()) 114.dp else 0.dp),
                                    contentPadding = PaddingValues(start = 20.dp, end = 12.dp, top = 6.dp, bottom = 10.dp),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    itemsIndexed(doubanCategories, key = { _, it -> it.typeId }) { cIdx, cat ->
                                        val sel = doubanCategoryId == cat.typeId
                                        val cReq = remember(cat.typeId) { FocusRequester() }
                                        DisposableEffect(cat.typeId, cReq) {
                                            catFocusRequesters[cat.typeId] = cReq
                                            onDispose {
                                                if (catFocusRequesters[cat.typeId] === cReq) catFocusRequesters.remove(cat.typeId)
                                            }
                                        }
                                        TvActionButton(
                                            text = cat.typeName,
                                            selected = sel,
                                            accent = sel,
                                            fontSize = 17.5.sp,
                                            focusRequester = cReq,
                                            onFocused = { doubanCategoryId = cat.typeId },
                                            onClick = { doubanCategoryId = cat.typeId },
                                            modifier = Modifier.onPreviewKeyEvent { ev ->
                                                if (ev.type == KeyEventType.KeyDown) {
                                                    when (ev.nativeKeyEvent.keyCode) {
                                                        android.view.KeyEvent.KEYCODE_DPAD_UP -> {
                                                            runCatching { searchTabBtnFocus.requestFocus() }
                                                            return@onPreviewKeyEvent true
                                                        }
                                                        android.view.KeyEvent.KEYCODE_DPAD_RIGHT -> {
                                                            if (cIdx + 1 < doubanCategories.size) {
                                                                focusCategoryButton(doubanCategories[cIdx + 1].typeId)
                                                                return@onPreviewKeyEvent true
                                                            }
                                                        }
                                                        android.view.KeyEvent.KEYCODE_DPAD_LEFT -> {
                                                            if (cIdx > 0) {
                                                                focusCategoryButton(doubanCategories[cIdx - 1].typeId)
                                                                return@onPreviewKeyEvent true
                                                            }
                                                        }
                                                        android.view.KeyEvent.KEYCODE_DPAD_DOWN -> {
                                                            if (hasHistoryRow && watchHistory.isNotEmpty()) {
                                                                scope.launch {
                                                                    homeListState.animateScrollToItem(0)
                                                                    kotlinx.coroutines.delay(25L)
                                                                    runCatching { historyFocusReqs[0]?.requestFocus() }
                                                                }
                                                                return@onPreviewKeyEvent true
                                                            } else if (wallRows.isNotEmpty()) {
                                                                scope.launch {
                                                                    homeListState.animateScrollToItem(0)
                                                                    kotlinx.coroutines.delay(25L)
                                                                    runCatching { wallFocusRequesters[0 to 0]?.requestFocus() }
                                                                }
                                                                return@onPreviewKeyEvent true
                                                            }
                                                        }
                                                    }
                                                }
                                                false
                                            }
                                        )
                                    }
                                }

                                if ((displayWallItems.isEmpty() && (isLoadingConfig || isLoadingDoubanWall)) || isLoadingDetail) {
                                    Box(modifier = Modifier.fillMaxWidth().padding(12.dp), contentAlignment = Alignment.Center) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = TvFocusBorderColor)
                                            TvSingleLineText(
                                                text = when {
                                                    isLoadingConfig -> "正在同步影视源配置..."
                                                    isLoadingDetail -> "正在加载影片详情..."
                                                    else -> "正在加载近期热播..."
                                                },
                                                fontSize = 14.sp,
                                                color = TvTextSecondary
                                            )
                                        }
                                    }
                                }

                                @OptIn(ExperimentalFoundationApi::class)
                                // 主页海报墙滚动完全由 focusHomeListTarget 精确接管，禁用系统 BringIntoView 自动滚动避免双重动画打架抖动
                                val stableBringIntoViewSpec = remember {
                                    object : BringIntoViewSpec {
                                        override fun calculateScrollDistance(
                                            offset: Float,
                                            size: Float,
                                            containerSize: Float
                                        ): Float = 0f
                                    }
                                }
                                CompositionLocalProvider(LocalBringIntoViewSpec provides stableBringIntoViewSpec) {
                                LazyColumn(
                                    state = homeListState,
                                    contentPadding = PaddingValues(top = 6.dp, bottom = 22.dp),
                                    verticalArrangement = Arrangement.spacedBy(14.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    if (hasHistoryRow) {
                                        item(key = "__watch_history_row__") {
                                            Column(
                                                modifier = Modifier.fillMaxWidth(),
                                                verticalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                TvSingleLineText(
                                                    text = "最近观看",
                                                    color = TvFocusBorderColor,
                                                    fontSize = 15.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier.padding(horizontal = 20.dp)
                                                )
                                                BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                                                    val cardW = ((maxWidth - 40.dp - 14.dp * 5) / 6f).coerceAtLeast(96.dp)
                                                    LazyRow(
                                                        state = historyRowState,
                                                        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 6.dp),
                                                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                                                    ) {
                                                        itemsIndexed(
                                                            items = watchHistory,
                                                            key = { idx, h -> "hist_${idx}_${h.siteKey}_${h.vodId}" }
                                                        ) { hIdx, h ->
                                                            val histItemKey = "hist_${hIdx}_${h.siteKey}_${h.vodId}"
                                                            val hReq = remember(h.siteKey, h.vodId, hIdx) { FocusRequester() }
                                                            DisposableEffect(hIdx, histItemKey, hReq) {
                                                                historyFocusReqs[hIdx] = hReq
                                                                homePosterKeyFocusRequesters[histItemKey] = hReq
                                                                onDispose {
                                                                    if (historyFocusReqs[hIdx] === hReq) historyFocusReqs.remove(hIdx)
                                                                    if (homePosterKeyFocusRequesters[histItemKey] === hReq) homePosterKeyFocusRequesters.remove(histItemKey)
                                                                }
                                                            }
                                                            TvFocusCard(
                                                                onClick = {
                                                                    openVodItem(
                                                                        item = VodItem(
                                                                            vodId = h.vodId,
                                                                            vodName = h.vodName,
                                                                            vodPic = h.vodPic,
                                                                            siteKey = h.siteKey,
                                                                            siteName = h.siteName
                                                                        ),
                                                                        resumeLine = h.lineIndex,
                                                                        resumeEp = h.episodeIndex,
                                                                        resumePosMs = h.positionMs,
                                                                        resumeEpName = h.episodeName
                                                                    )
                                                                },
                                                                focusScale = 1.055f,
                                                                focusedBorderColor = TvFocusBorderColor.copy(alpha = 0.78f),
                                                                focusedBorderWidth = 2.5.dp,
                                                                focusRequester = hReq,
                                                                onFocused = { lastFocusedHomeVodKeyRef[0] = histItemKey },
                                                                onLongClick = {
                                                                    pendingDeleteHistoryIndex = hIdx
                                                                    pendingDeleteHistoryItem = h
                                                                },
                                                                shape = RoundedCornerShape(12.dp),
                                                                modifier = Modifier
                                                                    .width(cardW)
                                                                    .onPreviewKeyEvent { ev ->
                                                                        if (ev.type == KeyEventType.KeyDown) {
                                                                            when (ev.nativeKeyEvent.keyCode) {
                                                                                android.view.KeyEvent.KEYCODE_DPAD_RIGHT -> {
                                                                                    if (hIdx + 1 < watchHistory.size) {
                                                                                        val nextIdx = hIdx + 1
                                                                                        val info = historyRowState.layoutInfo
                                                                                        val targetInfo = info.visibleItemsInfo.firstOrNull { it.index == nextIdx }
                                                                                        val fullyVis = targetInfo != null &&
                                                                                            targetInfo.offset >= info.viewportStartOffset &&
                                                                                            (targetInfo.offset + targetInfo.size) <= (info.viewportEndOffset - info.afterContentPadding)
                                                                                        if (fullyVis) {
                                                                                            runCatching { historyFocusReqs[nextIdx]?.requestFocus() }
                                                                                        } else {
                                                                                            scope.launch {
                                                                                                if (targetInfo != null) {
                                                                                                    val delta = (targetInfo.offset + targetInfo.size) - (info.viewportEndOffset - info.afterContentPadding) + 28
                                                                                                    if (delta > 0) historyRowState.scrollBy(delta.toFloat())
                                                                                                } else {
                                                                                                    historyRowState.scrollToItem(nextIdx)
                                                                                                }
                                                                                                kotlinx.coroutines.delay(20L)
                                                                                                runCatching { historyFocusReqs[nextIdx]?.requestFocus() }
                                                                                            }
                                                                                        }
                                                                                    }
                                                                                    return@onPreviewKeyEvent true
                                                                                }
                                                                                android.view.KeyEvent.KEYCODE_DPAD_LEFT -> {
                                                                                    if (hIdx > 0) {
                                                                                        val prevIdx = hIdx - 1
                                                                                        val info = historyRowState.layoutInfo
                                                                                        val targetInfo = info.visibleItemsInfo.firstOrNull { it.index == prevIdx }
                                                                                        val fullyVis = targetInfo != null &&
                                                                                            targetInfo.offset >= (info.viewportStartOffset + info.beforeContentPadding) &&
                                                                                            (targetInfo.offset + targetInfo.size) <= info.viewportEndOffset
                                                                                        if (fullyVis) {
                                                                                            runCatching { historyFocusReqs[prevIdx]?.requestFocus() }
                                                                                        } else {
                                                                                            scope.launch {
                                                                                                if (targetInfo != null) {
                                                                                                    val delta = targetInfo.offset - (info.viewportStartOffset + info.beforeContentPadding) - 28
                                                                                                    if (delta < 0) historyRowState.scrollBy(delta.toFloat())
                                                                                                } else {
                                                                                                    historyRowState.scrollToItem(prevIdx)
                                                                                                }
                                                                                                kotlinx.coroutines.delay(20L)
                                                                                                runCatching { historyFocusReqs[prevIdx]?.requestFocus() }
                                                                                            }
                                                                                        }
                                                                                    }
                                                                                    return@onPreviewKeyEvent true
                                                                                }
                                                                                android.view.KeyEvent.KEYCODE_DPAD_UP -> {
                                                                                    focusCategoryButton(doubanCategoryId)
                                                                                    return@onPreviewKeyEvent true
                                                                                }
                                                                                android.view.KeyEvent.KEYCODE_DPAD_DOWN -> {
                                                                                    if (wallRows.isNotEmpty()) {
                                                                                        val targetCol = (hIdx % 6).coerceAtMost(wallRows[0].lastIndex)
                                                                                        focusHomeListTarget(1, movingDown = true) {
                                                                                            wallFocusRequesters[0 to targetCol]
                                                                                        }
                                                                                        return@onPreviewKeyEvent true
                                                                                    }
                                                                                }
                                                                            }
                                                                        }
                                                                        false
                                                                    }
                                                            ) { isFocused ->
                                                                Column {
                                                                    Box(
                                                                        modifier = Modifier
                                                                            .fillMaxWidth()
                                                                            .aspectRatio(0.80f)
                                                                    ) {
                                                                        TvBoxPosterImage(
                                                                            url = h.vodPic,
                                                                            contentDescription = h.vodName,
                                                                            modifier = Modifier.fillMaxSize()
                                                                        )
                                                                        val histSiteLabel = h.siteName.ifBlank { h.siteKey }
                                                                        if (histSiteLabel.isNotBlank()) {
                                                                            Box(
                                                                                modifier = Modifier
                                                                                    .align(Alignment.TopStart)
                                                                                    .padding(6.dp)
                                                                                    .clip(RoundedCornerShape(6.dp))
                                                                                    .background(Color.Black.copy(alpha = 0.68f))
                                                                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                                                                            ) {
                                                                                TvSingleLineText(
                                                                                    text = histSiteLabel,
                                                                                    color = Color(0xFF7DD3FC),
                                                                                    fontSize = 10.5.sp,
                                                                                    fontWeight = FontWeight.SemiBold,
                                                                                    marquee = isFocused
                                                                                )
                                                                            }
                                                                        }
                                                                        if (h.positionMs >= 3000L || h.episodeName.isNotBlank()) {
                                                                            val hasPos = h.positionMs >= 3000L
                                                                            val hasEp = h.episodeName.isNotBlank()
                                                                            Row(
                                                                                modifier = Modifier
                                                                                    .align(Alignment.BottomCenter)
                                                                                    .fillMaxWidth(),
                                                                                verticalAlignment = Alignment.Bottom,
                                                                                horizontalArrangement = Arrangement.SpaceBetween
                                                                            ) {
                                                                                if (hasPos) {
                                                                                    val histTotalSec = (h.positionMs / 1000L).coerceAtLeast(0L)
                                                                                    val histH = histTotalSec / 3600L
                                                                                    val histM = (histTotalSec % 3600L) / 60L
                                                                                    val histS = histTotalSec % 60L
                                                                                    val histPosLabel = if (histH > 0L) {
                                                                                        String.format(java.util.Locale.ROOT, "%d:%02d:%02d", histH, histM, histS)
                                                                                    } else {
                                                                                        String.format(java.util.Locale.ROOT, "%02d:%02d", histM, histS)
                                                                                    }
                                                                                    Surface(
                                                                                        color = Color(0xA6334155),
                                                                                        shape = RoundedCornerShape(topEnd = 8.dp)
                                                                                    ) {
                                                                                        TvSingleLineText(
                                                                                            text = histPosLabel,
                                                                                            color = Color.White,
                                                                                            fontSize = 11.5.sp,
                                                                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                                                        )
                                                                                    }
                                                                                } else {
                                                                                    Spacer(Modifier.weight(1f))
                                                                                }
                                                                                if (hasPos && hasEp) {
                                                                                    Spacer(Modifier.width(8.dp))
                                                                                }
                                                                                if (hasEp) {
                                                                                    Surface(
                                                                                        color = Color(0xA6334155),
                                                                                        shape = RoundedCornerShape(topStart = 8.dp),
                                                                                        modifier = if (hasPos) Modifier.weight(1f, fill = false) else Modifier
                                                                                    ) {
                                                                                        TvSingleLineText(
                                                                                            text = h.episodeName,
                                                                                            color = Color.White,
                                                                                            fontSize = 11.5.sp,
                                                                                            marquee = isFocused,
                                                                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                                                        )
                                                                                    }
                                                                                }
                                                                            }
                                                                        }
                                                                    }
                                                                    val displayHistTitle = remember(h.siteKey, h.vodId, h.vodName) {
                                                                        if (h.siteKey == "__openlist__" && h.vodId.contains('/')) {
                                                                            val raw = h.vodId.trim().replace(Regex("/+"), "/")
                                                                            val hasVideoExt = Regex("""(?i)\.(?:mp4|mkv|avi|ts|m2ts|mov|flv|wmv|webm|rmvb|iso|mpg|mpeg|m4v)$""").containsMatchIn(raw)
                                                                            val folder = (if (hasVideoExt) raw.substringBeforeLast('/') else raw).trimEnd('/')
                                                                            val parts = folder.split('/').map { it.trim() }.filter { it.isNotBlank() }
                                                                            val seasonLike = Regex("""^(?:s\d{1,2}|season\s*\d{1,2}|第[一二三四五六七八九十\d]+[季部])$""", RegexOption.IGNORE_CASE)
                                                                            parts.lastOrNull { !seasonLike.matches(it) } ?: parts.lastOrNull() ?: h.vodName
                                                                        } else h.vodName
                                                                    }
                                                                    TvSingleLineText(
                                                                        text = displayHistTitle,
                                                                        color = TvTextPrimary,
                                                                        fontSize = 16.sp,
                                                                        fontWeight = FontWeight.SemiBold,
                                                                        marquee = isFocused,
                                                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                                                                    )
                                                                }
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }

                                    itemsIndexed(
                                        items = wallRows,
                                        key = { rowIdx, _ -> "wall_row_${doubanCategoryId}_$rowIdx" }
                                    ) { rowIdx, rowItems ->
                                        val listItemIdx = if (hasHistoryRow) rowIdx + 1 else rowIdx
                                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                            if (rowIdx == 0) {
                                                TvSingleLineText(
                                                    text = if (doubanCategoryId == "all") "近期热播" else doubanCategories.firstOrNull { it.typeId == doubanCategoryId }?.typeName ?: "影视推荐",
                                                    color = TvTextSecondary,
                                                    fontSize = 14.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    modifier = Modifier.padding(horizontal = 20.dp)
                                                )
                                            }
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(horizontal = 20.dp, vertical = 6.dp),
                                                horizontalArrangement = Arrangement.spacedBy(14.dp)
                                            ) {
                                                rowItems.forEachIndexed { colIdx, item ->
                                                    val homeKey = "${doubanCategoryId}_${item.vodId}"
                                                    val cardFocusReq = remember(homeKey) { FocusRequester() }
                                                    DisposableEffect(rowIdx, colIdx, homeKey, cardFocusReq) {
                                                        wallFocusRequesters[rowIdx to colIdx] = cardFocusReq
                                                        homePosterKeyFocusRequesters[homeKey] = cardFocusReq
                                                        onDispose {
                                                            if (wallFocusRequesters[rowIdx to colIdx] === cardFocusReq) {
                                                                wallFocusRequesters.remove(rowIdx to colIdx)
                                                            }
                                                            if (homePosterKeyFocusRequesters[homeKey] === cardFocusReq) {
                                                                homePosterKeyFocusRequesters.remove(homeKey)
                                                            }
                                                        }
                                                    }
                                                    TvFocusCard(
                                                        onClick = {
                                                            isSearchPage = true
                                                            searchQuery = item.vodName
                                                            performSearch(item.vodName)
                                                        },
                                                        focusScale = 1.055f,
                                                        focusedBorderColor = TvFocusBorderColor.copy(alpha = 0.78f),
                                                        focusedBorderWidth = 2.5.dp,
                                                        focusRequester = cardFocusReq,
                                                        onFocused = { lastFocusedHomeVodKeyRef[0] = homeKey },
                                                        shape = RoundedCornerShape(12.dp),
                                                        modifier = Modifier
                                                            .weight(1f)
                                                            .onPreviewKeyEvent { ev ->
                                                                if (ev.type == KeyEventType.KeyDown) {
                                                                    when (ev.nativeKeyEvent.keyCode) {
                                                                        android.view.KeyEvent.KEYCODE_DPAD_RIGHT -> {
                                                                            if (colIdx + 1 < rowItems.size) {
                                                                                runCatching { wallFocusRequesters[rowIdx to (colIdx + 1)]?.requestFocus() }
                                                                            }
                                                                            return@onPreviewKeyEvent true
                                                                        }
                                                                        android.view.KeyEvent.KEYCODE_DPAD_LEFT -> {
                                                                            if (colIdx > 0) {
                                                                                runCatching { wallFocusRequesters[rowIdx to (colIdx - 1)]?.requestFocus() }
                                                                            }
                                                                            return@onPreviewKeyEvent true
                                                                        }
                                                                        android.view.KeyEvent.KEYCODE_DPAD_DOWN -> {
                                                                            if (rowIdx + 1 < wallRows.size) {
                                                                                val nextRow = rowIdx + 1
                                                                                val nextCol = colIdx.coerceAtMost(wallRows[nextRow].lastIndex)
                                                                                val nextListIdx = if (hasHistoryRow) nextRow + 1 else nextRow
                                                                                focusHomeListTarget(nextListIdx, movingDown = true) {
                                                                                    wallFocusRequesters[nextRow to nextCol]
                                                                                }
                                                                            }
                                                                            return@onPreviewKeyEvent true
                                                                        }
                                                                        android.view.KeyEvent.KEYCODE_DPAD_UP -> {
                                                                            if (rowIdx > 0) {
                                                                                val prevRow = rowIdx - 1
                                                                                val prevCol = colIdx.coerceAtMost(wallRows[prevRow].lastIndex)
                                                                                val prevListIdx = if (hasHistoryRow) prevRow + 1 else prevRow
                                                                                focusHomeListTarget(prevListIdx, movingDown = false) {
                                                                                    wallFocusRequesters[prevRow to prevCol]
                                                                                }
                                                                                return@onPreviewKeyEvent true
                                                                            } else if (hasHistoryRow) {
                                                                                val targetH = colIdx.coerceAtMost(watchHistory.lastIndex)
                                                                                focusHomeListTarget(0, movingDown = false) {
                                                                                    historyFocusReqs[targetH]
                                                                                }
                                                                                return@onPreviewKeyEvent true
                                                                            } else {
                                                                                focusCategoryButton(doubanCategoryId)
                                                                                return@onPreviewKeyEvent true
                                                                            }
                                                                        }
                                                                    }
                                                                }
                                                                false
                                                            }
                                                    ) { isFocused ->
                                                        Column {
                                                            Box(
                                                                modifier = Modifier
                                                                    .fillMaxWidth()
                                                                    .aspectRatio(0.80f)
                                                            ) {
                                                                TvBoxPosterImage(
                                                                    url = item.vodPic,
                                                                    contentDescription = item.vodName,
                                                                    modifier = Modifier.fillMaxSize()
                                                                )
                                                                if (item.vodRemarks.isNotBlank()) {
                                                                    Surface(
                                                                        color = Color(0xA6334155),
                                                                        shape = RoundedCornerShape(topStart = 8.dp),
                                                                        modifier = Modifier.align(Alignment.BottomEnd)
                                                                    ) {
                                                                        TvSingleLineText(
                                                                            text = item.vodRemarks,
                                                                            color = Color.White,
                                                                            fontSize = 11.5.sp,
                                                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                                        )
                                                                    }
                                                                }
                                                            }
                                                            TvSingleLineText(
                                                                text = item.vodName,
                                                                color = TvTextPrimary,
                                                                fontSize = 16.sp,
                                                                fontWeight = FontWeight.SemiBold,
                                                                marquee = isFocused,
                                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                                                            )
                                                        }
                                                    }
                                                }
                                                if (rowItems.size < 6) {
                                                    repeat(6 - rowItems.size) {
                                                        Spacer(Modifier.weight(1f))
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                                }
                            }
                        }
                    }
                }
            }
        }
        if (lanUrl.isNotBlank()) {
            TvFocusCard(
                onClick = {
                    pendingRestoreFocus = topQrCardFocus
                    showTopQrDialog = true
                },
                focusRequester = topQrCardFocus,
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 8.dp, end = 18.dp)
                    .onPreviewKeyEvent { ev ->
                        if (ev.type == KeyEventType.KeyDown &&
                            selectedDetail == null && !isSearchPage &&
                            (ev.nativeKeyEvent.keyCode == android.view.KeyEvent.KEYCODE_DPAD_LEFT ||
                                ev.nativeKeyEvent.keyCode == android.view.KeyEvent.KEYCODE_DPAD_DOWN)
                        ) {
                            focusCategoryButton(doubanCategoryId)
                            true
                        } else false
                    }
            ) { _ ->
                topQrBmp?.let { bmp ->
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = "手机扫码遥控推送",
                        modifier = Modifier
                            .size(82.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color.White)
                            .padding(1.dp)
                    )
                }
            }
        }
        }
    }

    LaunchedEffect(showEpisodeDownloadDialog) {
        if (showEpisodeDownloadDialog) {
            sharedExoPlayer.pause()
            localExoPlayer.pause()
        } else if (!userPaused && selectedDetail != null) {
            activeExoPlayer.playWhenReady = true
            activeExoPlayer.play()
        }
    }
    if (showDownloadNoticeDialog) {
        androidx.compose.ui.window.Dialog(
            onDismissRequest = {
                showDownloadNoticeDialog = false
                showEpisodeDownloadDialog = true
            },
            properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)
        ) {
            val maxNoticeHeight = (LocalConfiguration.current.screenHeightDp * 0.88f).dp.coerceAtMost(480.dp)
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 6.dp,
                modifier = Modifier
                    .fillMaxWidth(0.92f)
                    .widthIn(max = 520.dp)
                    .heightIn(max = maxNoticeHeight)
            ) {
                Column(
                    modifier = Modifier
                        .verticalScroll(rememberScrollState())
                        .padding(18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        Text(
                            text = "以后不再提示",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .clickable {
                                    TvBoxDownloadNoticePrefs.dismissForever(context)
                                    showDownloadNoticeDialog = false
                                    showEpisodeDownloadDialog = true
                                }
                                .padding(horizontal = 4.dp, vertical = 2.dp)
                        )
                    }
                    Text(
                        text = "离线下载提示",
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "因各站点可能存在限制，建议先下载 1 集并确认可以正常离线观看后，再下载更多剧集。\n\n若当前节点下载的剧集无法观看，请尝试更换其他节点进行下载。",
                        fontSize = 14.sp,
                        lineHeight = 20.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Button(
                        onClick = {
                            showDownloadNoticeDialog = false
                            showEpisodeDownloadDialog = true
                        },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp)
                    ) {
                        Text("我已知晓", maxLines = 1, softWrap = false, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
    if (showEpisodeDownloadDialog && selectedDetail != null) {
        val detail = selectedDetail!!
        val line = detail.playLines.getOrNull(currentLineIndex)
        if (line != null) {
            val resolvedDownloadSite = parsedConfig?.sites?.firstOrNull { it.key == detail.item.siteKey } ?: activeSite
            TvBoxEpisodeDownloadDialog(
                vodName = detail.item.vodName,
                site = resolvedDownloadSite,
                siteKey = detail.item.siteKey.ifBlank { resolvedDownloadSite?.key.orEmpty() },
                siteApi = detail.item.siteApi.ifBlank { resolvedDownloadSite?.effectiveApi.orEmpty() },
                vodId = detail.item.vodId,
                episodes = line.episodes,
                currentEpisodeIndex = currentEpisodeIndex,
                currentDanmakuComments = danmakuComments,
                repo = repo,
                danmakuMgr = danmakuMgr,
                downloadManager = dm,
                downloadThreads = tvDownloadThreads,
                showInGallery = tvShowInGallery,
                onDanmakuSaved = { danmakuCacheVersion++ },
                onDismiss = { showEpisodeDownloadDialog = false }
            )
        } else {
            showEpisodeDownloadDialog = false
        }
    }

    // ==================== 源与弹幕管理弹窗 ====================
    if (showSearchLogDialog) {
        val clipboard = androidx.compose.ui.platform.LocalClipboardManager.current
        AlertDialog(
            onDismissRequest = { showSearchLogDialog = false },
            title = { Text("搜索诊断日志", maxLines = 1) },
            text = {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 180.dp, max = 420.dp)
                        .verticalScroll(rememberScrollState())
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
                        .padding(10.dp)
                ) {
                    androidx.compose.foundation.text.selection.SelectionContainer {
                        Text(
                            text = searchLogText,
                            fontSize = 11.sp,
                            fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                            lineHeight = 15.sp
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        clipboard.setText(androidx.compose.ui.text.AnnotatedString(searchLogText))
                        Toast.makeText(context, "已复制搜索日志", Toast.LENGTH_SHORT).show()
                    }
                ) { Text("复制", maxLines = 1) }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(onClick = { searchLogText = repo.getSearchLogsText() }) {
                        Text("刷新", maxLines = 1)
                    }
                    TextButton(onClick = { showSearchLogDialog = false }) {
                        Text("关闭", maxLines = 1)
                    }
                }
            }
        )
    }

    val handleToggleBlockAdultContent: (Boolean) -> Unit = { enabled ->
        blockAdultContent = enabled
        repo.setBlockAdultContent(enabled)
        if (enabled) {
            parsedConfig?.let { cur ->
                val filteredSites = cur.sites.filterNot { repo.isAdultSite(it) }
                val filteredRepos = cur.repos.filterNot { repo.isAdultRepo(it) }
                if (filteredSites.size != cur.sites.size || filteredRepos.size != cur.repos.size) {
                    parsedConfig = cur.copy(sites = filteredSites, repos = filteredRepos)
                    if (activeSite != null && repo.isAdultSite(activeSite!!)) {
                        activeSite = filteredSites.firstOrNull { it.isAnySupported } ?: filteredSites.firstOrNull()
                    }
                }
            }
            knownSitesByKey.entries.removeAll { repo.isAdultSite(it.value) }
            knownSitesByApi.entries.removeAll { repo.isAdultSite(it.value) }
            repo.startOrganizeAllSources(forceRestart = true)
            Toast.makeText(context, "已开启屏蔽成人内容，正在自动整理源站点", Toast.LENGTH_SHORT).show()
        } else {
            repo.startOrganizeAllSources(forceRestart = true)
            subscriptions.firstOrNull { it.id == activeSubId }?.let { activeSub ->
                loadSubscription(activeSub, silent = true)
            }
            Toast.makeText(context, "已关闭屏蔽成人内容，正在重新整理源站点", Toast.LENGTH_SHORT).show()
        }
    }

    if (showFullscreenSourcePicker && selectedDetail != null) {
        val pickerDetail = selectedDetail!!
        Dialog(
            onDismissRequest = { showFullscreenSourcePicker = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            val closeBtnFocusReq = remember { FocusRequester() }
            val sourceFocusReqs = remember { mutableMapOf<Int, FocusRequester>() }
            val sourceListState = rememberLazyListState()
            val targetFocusIdx = remember(fullscreenSourceCandidates, pickerDetail.item.siteKey, pickerDetail.item.vodId) {
                fullscreenSourceCandidates.indexOfFirst {
                    it.siteKey == pickerDetail.item.siteKey && it.vodId == pickerDetail.item.vodId
                }.let { if (it >= 0) it else 0 }
            }
            var hasAutoFocusedList by remember { mutableStateOf(false) }
            LaunchedEffect(fullscreenSourceCandidates.size, targetFocusIdx) {
                if (fullscreenSourceCandidates.isEmpty()) {
                    kotlinx.coroutines.delay(60L)
                    runCatching { closeBtnFocusReq.requestFocus() }
                } else if (!hasAutoFocusedList) {
                    if (targetFocusIdx > 0) {
                        runCatching { sourceListState.scrollToItem(targetFocusIdx) }
                    }
                    kotlinx.coroutines.delay(70L)
                    val ok = runCatching {
                        sourceFocusReqs[targetFocusIdx]?.requestFocus()
                        true
                    }.getOrDefault(false)
                    if (!ok) {
                        kotlinx.coroutines.delay(140L)
                        runCatching {
                            (sourceFocusReqs[targetFocusIdx] ?: sourceFocusReqs[0])?.requestFocus()
                        }
                    }
                    hasAutoFocusedList = true
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.35f))
                    .pointerInput(Unit) {
                        detectTapGestures { showFullscreenSourcePicker = false }
                    }
            ) {
                Surface(
                    color = Color(0xD8252830),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .padding(end = 16.dp, top = 16.dp, bottom = 16.dp)
                        .width(340.dp)
                        .fillMaxHeight()
                        .pointerInput(Unit) {
                            detectTapGestures { /* 阻止点击穿透到遮罩层 */ }
                        }
                ) {
                    Column(
                        modifier = Modifier.fillMaxSize().padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "切换片源 (${fullscreenSourceCandidates.size})",
                                color = Color.White,
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                modifier = Modifier.weight(1f)
                            )
                            if (isLoadingFullscreenSources) {
                                CircularProgressIndicator(
                                    color = Color.White,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                            } else {
                                IconButton(
                                    onClick = { refreshFullscreenSourcePicker(pickerDetail) },
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Icon(Icons.Rounded.Refresh, contentDescription = "刷新测速", tint = Color.White, modifier = Modifier.size(17.dp))
                                }
                            }
                            IconButton(
                                onClick = { showFullscreenSourcePicker = false },
                                modifier = Modifier
                                    .size(36.dp)
                                    .focusRequester(closeBtnFocusReq)
                            ) {
                                Icon(Icons.Rounded.Close, contentDescription = "关闭", tint = Color.White, modifier = Modifier.size(18.dp))
                            }
                        }
                        if (fullscreenSourceCandidates.isEmpty()) {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Text(
                                    text = if (isLoadingFullscreenSources) "正在搜索并测速可用片源..." else "暂无其他可用片源",
                                    color = Color.White.copy(alpha = 0.78f),
                                    fontSize = 12.sp
                                )
                            }
                        } else {
                            val pullRefreshConn = remember(pickerDetail, isLoadingFullscreenSources) {
                                object : androidx.compose.ui.input.nestedscroll.NestedScrollConnection {
                                    override fun onPostScroll(
                                        consumed: Offset,
                                        available: Offset,
                                        source: androidx.compose.ui.input.nestedscroll.NestedScrollSource
                                    ): Offset {
                                        if (available.y > 24f &&
                                            sourceListState.firstVisibleItemIndex == 0 &&
                                            sourceListState.firstVisibleItemScrollOffset == 0 &&
                                            !isLoadingFullscreenSources
                                        ) {
                                            refreshFullscreenSourcePicker(pickerDetail)
                                        }
                                        return Offset.Zero
                                    }
                                }
                            }
                            LazyColumn(
                                state = sourceListState,
                                verticalArrangement = Arrangement.spacedBy(5.dp),
                                modifier = Modifier
                                    .fillMaxSize()
                                    .nestedScroll(pullRefreshConn)
                            ) {
                                itemsIndexed(fullscreenSourceCandidates) { idx, cand ->
                                    val isCurrent = cand.siteKey == pickerDetail.item.siteKey && cand.vodId == pickerDetail.item.vodId
                                    val itemReq = remember(idx) { FocusRequester() }
                                    DisposableEffect(idx) {
                                        sourceFocusReqs[idx] = itemReq
                                        onDispose { sourceFocusReqs.remove(idx) }
                                    }
                                    TvFocusCard(
                                        onClick = {
                                            showFullscreenSourcePicker = false
                                            switchToSourceCandidate(cand)
                                        },
                                        selected = isCurrent,
                                        focusScale = 1.02f,
                                        focusRequester = itemReq,
                                        shape = RoundedCornerShape(8.dp),
                                        containerColor = Color(0xFF0F172A).copy(alpha = 0.84f),
                                        selectedContainerColor = Color(0xFF0369A1),
                                        focusedContainerColor = Color(0xFF1E293B),
                                        focusedBorderColor = Color(0xFF38BDF8),
                                        modifier = Modifier.fillMaxWidth()
                                    ) { _ ->
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 10.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.weight(1f),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Text(
                                                    text = cand.siteName.ifBlank { cand.siteKey },
                                                    color = Color.White,
                                                    fontSize = 12.5.sp,
                                                    fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f, fill = false)
                                                )
                                                if (isCurrent) {
                                                    Surface(
                                                        color = Color(0xFF0284C7),
                                                        shape = RoundedCornerShape(4.dp)
                                                    ) {
                                                        Text(
                                                            text = "当前",
                                                            color = Color.White,
                                                            fontSize = 9.5.sp,
                                                            fontWeight = FontWeight.SemiBold,
                                                            maxLines = 1,
                                                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                                        )
                                                    }
                                                }
                                            }
                                            Row(
                                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                if (cand.episodeCount > 0) {
                                                    Text(
                                                        text = "${cand.episodeCount}集",
                                                        color = Color.White.copy(alpha = 0.78f),
                                                        fontSize = 10.sp,
                                                        maxLines = 1
                                                    )
                                                }
                                                if (cand.resolutionLabel.isNotBlank()) {
                                                    Surface(
                                                        shape = RoundedCornerShape(4.dp),
                                                        color = Color(0xCC1E6FE6)
                                                    ) {
                                                        Text(
                                                            text = cand.resolutionLabel,
                                                            color = Color.White,
                                                            fontSize = 9.5.sp,
                                                            fontWeight = FontWeight.SemiBold,
                                                            maxLines = 1,
                                                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                                        )
                                                    }
                                                }
                                                if (cand.speedKbps > 0.0) {
                                                    val spdStr = if (cand.speedKbps >= 1024.0) {
                                                        String.format(java.util.Locale.US, "%.1fMB/s", cand.speedKbps / 1024.0)
                                                    } else {
                                                        "${cand.speedKbps.toInt()}KB/s"
                                                    }
                                                    val spdColor = when {
                                                        cand.speedKbps >= 1024.0 -> Color(0xFF4CD964)
                                                        cand.speedKbps >= 300.0 -> Color(0xFFFFA726)
                                                        else -> Color.White.copy(alpha = 0.8f)
                                                    }
                                                    Text(spdStr, color = spdColor, fontSize = 10.sp, maxLines = 1)
                                                }
                                                if (cand.latencyMs > 0) {
                                                    val latStr = if (cand.latencyMs >= 1000) {
                                                        String.format(java.util.Locale.US, "%.1fs", cand.latencyMs / 1000f)
                                                    } else {
                                                        "${cand.latencyMs}ms"
                                                    }
                                                    val latColor = when {
                                                        cand.latencyMs < 600 -> Color(0xFF4CD964)
                                                        cand.latencyMs < 1500 -> Color(0xFFFFA726)
                                                        else -> Color.White.copy(alpha = 0.78f)
                                                    }
                                                    Text(latStr, color = latColor, fontSize = 10.sp, maxLines = 1)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAppSettingsDialog) {
        TvAppSettingsDialog(
            lanUrl = lanUrl,
            blockAdultContent = blockAdultContent,
            onToggleBlockAdultContent = handleToggleBlockAdultContent,
            onOpenSkipSettings = { showSkipSettingsDialog = true },
            onUpdateFound = { info ->
                showAppSettingsDialog = false
                pendingUpdateInfo = info
            },
            onDismiss = { showAppSettingsDialog = false }
        )
    }

    pendingUpdateInfo?.let { info ->
        TvUpdatePromptDialog(
            updateInfo = info,
            onDismiss = { pendingUpdateInfo = null }
        )
    }

    if (showSkipSettingsDialog) {
        TvSkipSettingsDialog(
            showTitle = selectedDetail?.item?.vodName.orEmpty(),
            prefs = playerPrefs,
            onUpdate = { updated ->
                playerPrefs = updated
                TvBoxPlayerPreferences.saveForShow(context, selectedDetail?.item?.vodName.orEmpty(), updated)
            },
            onDismiss = { showSkipSettingsDialog = false }
        )
    }

    if (showCloudDriveFallbackDialog) {
        TvBoxCloudDriveLoginDialog(
            onDismiss = { showCloudDriveFallbackDialog = false },
            onCredentialChanged = { repo.clearSpiderInstances() }
        )
    }

    if (showOrganizeDialog) {
        TvBoxOrganizeDialog(
            state = organizeState,
            onMinimize = {
                showOrganizeDialog = false
                Toast.makeText(context, "已最小化，正在后台继续整理", Toast.LENGTH_SHORT).show()
            },
            onRestart = { repo.startOrganizeAllSources() },
            onDismiss = { showOrganizeDialog = false }
        )
    }

    if (showSettingsDialog) {
        TvBoxSettingsDialog(
            downloadManager = dm,
            onCloudDriveAuthUpdated = { repo.clearSpiderInstances() },
            organizeState = organizeState,
            onOrganizeAll = { repo.startOrganizeAllSources() },
            onRefreshSingleSub = { sub -> repo.refreshSingleSubscription(sub) },
            subscriptions = subscriptions,
            activeSubId = activeSubId,
            danmakuSources = danmakuSources,
            activeDanmakuSourceId = activeDanmakuSourceId,
            searchThreads = tvSearchThreads,
            onSearchThreadsChange = { t ->
                tvSearchThreads = t
                repo.setSearchThreads(t)
            },
            downloadThreads = tvDownloadThreads,
            onDownloadThreadsChange = { t ->
                tvDownloadThreads = t
                repo.setDownloadThreads(t)
            },
            showDownloadedInGallery = tvShowInGallery,
            onShowDownloadedInGalleryChange = { show ->
                tvShowInGallery = show
                repo.setShowDownloadedInGallery(show)
            },
            blockAdultContent = blockAdultContent,
            onBlockAdultContentChange = handleToggleBlockAdultContent,
            onDismiss = {
                showSettingsDialog = false
                if (settingsDialogSourceDirty) {
                    settingsDialogSourceDirty = false
                    val nextActiveId = repo.getActiveSubscriptionId()
                    if (nextActiveId != activeSubId) {
                        activeSubId = nextActiveId
                        subscriptions.firstOrNull { it.id == nextActiveId }?.let { nextSub ->
                            loadSubscription(nextSub, preferFirstSite = true)
                        }
                    }
                    repo.startOrganizeAllSources(forceRestart = true)
                    Toast.makeText(context, "配置已变更，正在自动刷新订阅源", Toast.LENGTH_SHORT).show()
                }
            },
            onSelectSub = { sub ->
                if (!sub.enabled) {
                    Toast.makeText(context, "该影视源已关闭，请先开启后再切换", Toast.LENGTH_SHORT).show()
                } else {
                    repo.setActiveSubscriptionId(sub.id)
                    activeSubId = sub.id
                    showSettingsDialog = false
                    loadSubscription(sub, preferFirstSite = true)
                    if (settingsDialogSourceDirty) {
                        settingsDialogSourceDirty = false
                        repo.startOrganizeAllSources(forceRestart = true)
                    }
                }
            },
            onToggleSubEnabled = { id, enabled ->
                repo.setSubscriptionEnabled(id, enabled)
                subscriptions = repo.getSubscriptions()
                activeSubId = repo.getActiveSubscriptionId()
                settingsDialogSourceDirty = true
            },
            onAddSub = { name, url ->
                val created = repo.addSubscription(name, url)
                subscriptions = repo.getSubscriptions()
                activeSubId = created.id
                settingsDialogSourceDirty = true
                loadSubscription(created, preferFirstSite = true)
            },
            onEditSub = { id, name, url ->
                repo.updateSubscription(id, name, url)
                subscriptions = repo.getSubscriptions()
                settingsDialogSourceDirty = true
                if (activeSubId == id) {
                    subscriptions.firstOrNull { it.id == id }?.let { loadSubscription(it, preferFirstSite = true) }
                }
            },
            onDeleteSub = { id ->
                repo.deleteSubscription(id)
                subscriptions = repo.getSubscriptions()
                activeSubId = repo.getActiveSubscriptionId()
                settingsDialogSourceDirty = true
            },
            onSelectDanmaku = { id ->
                danmakuMgr.setActiveSourceId(id)
                activeDanmakuSourceId = id
            },
            onAddDanmaku = { name, url ->
                val added = danmakuMgr.addCustomSource(name, url)
                danmakuSources = danmakuMgr.getSources()
                activeDanmakuSourceId = added.id
            },
            onEditDanmaku = { id, name, url ->
                danmakuMgr.updateCustomSource(id, name, url)
                danmakuSources = danmakuMgr.getSources()
            },
            onDeleteDanmaku = { id ->
                danmakuMgr.deleteCustomSource(id)
                danmakuSources = danmakuMgr.getSources()
                activeDanmakuSourceId = danmakuMgr.getActiveSourceId()
            },
            onReorderSubs = { orderedIds ->
                repo.saveSubscriptionOrder(orderedIds)
                subscriptions = repo.getSubscriptions()
            },
            onReorderDanmaku = { orderedIds ->
                danmakuMgr.saveSourceOrder(orderedIds)
                danmakuSources = danmakuMgr.getSources()
            }
        )
    }

    browserFallbackItem?.let { fb ->
        AlertDialog(
            onDismissRequest = { browserFallbackItem = null },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text(fb.vodName, maxLines = 1, overflow = TextOverflow.Ellipsis) },
            text = {
                Text(
                    "当前配置中未匹配到可直连播放的 HTTP/CMS 片源（部分纯 JAR 插件源暂不支持直接解析），可在内置浏览器中搜索在线观看并自动嗅探视频。",
                    fontSize = 13.sp
                )
            },
            confirmButton = {
                Button(onClick = {
                    browserFallbackItem = null
                    isSearchPage = true
                    searchQuery = fb.vodName
                    performSearch(fb.vodName)
                }) {
                    Text("全网聚合搜片")
                }
            },
            dismissButton = {
                TextButton(onClick = { browserFallbackItem = null }) {
                    Text("关闭")
                }
            }
        )
    }

    // ==================== 首页长按删除单条观看历史二次确认弹窗 ====================
    pendingDeleteHistoryItem?.let { target ->
        val deleteBtnFocusReq = remember(target.siteKey, target.vodId) { FocusRequester() }
        var sawFreshConfirmDown by remember(target.siteKey, target.vodId) { mutableStateOf(false) }
        var dialogSoundReady by remember(target.siteKey, target.vodId) { mutableStateOf(false) }
        val restoreFocusOnCancel = {
            if (pendingDeleteHistoryIndex >= 0 && watchHistory.isNotEmpty()) {
                pendingPostDeleteHistoryFocusIdx = pendingDeleteHistoryIndex.coerceIn(0, watchHistory.lastIndex)
            }
            pendingDeleteHistoryItem = null
        }
        LaunchedEffect(target.siteKey, target.vodId) {
            kotlinx.coroutines.delay(60L)
            runCatching { deleteBtnFocusReq.requestFocus() }
            kotlinx.coroutines.delay(100L)
            dialogSoundReady = true
        }
        val siteLabel = target.siteName.ifBlank { target.siteKey }
        androidx.compose.ui.window.Dialog(
            onDismissRequest = restoreFocusOnCancel,
            properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = TvSurfaceDark,
                border = BorderStroke(1.dp, TvBorderSubtle),
                shadowElevation = 16.dp,
                modifier = Modifier
                    .widthIn(min = 340.dp, max = 460.dp)
                    .padding(horizontal = 24.dp)
                    .onPreviewKeyEvent { ev ->
                        val kc = ev.nativeKeyEvent.keyCode
                        val isConfirm = kc == android.view.KeyEvent.KEYCODE_DPAD_CENTER ||
                            kc == android.view.KeyEvent.KEYCODE_ENTER ||
                            kc == android.view.KeyEvent.KEYCODE_NUMPAD_ENTER
                        if (!isConfirm) return@onPreviewKeyEvent false
                        when (ev.type) {
                            KeyEventType.KeyDown -> {
                                if (ev.nativeKeyEvent.repeatCount == 0) {
                                    sawFreshConfirmDown = true
                                    false
                                } else {
                                    // 吞掉长按唤起弹窗期间持续发出的重复 KeyDown
                                    true
                                }
                            }
                            KeyEventType.KeyUp -> {
                                // 必须先收到弹窗打开后的一次全新 KeyDown，才放行 KeyUp；直接吞掉长按松手的那次 KeyUp
                                !sawFreshConfirmDown
                            }
                            else -> false
                        }
                    }
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 22.dp, vertical = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Text(
                        text = "删除观看历史",
                        color = TvTextPrimary,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = buildString {
                            append("确定要删除「${target.vodName}」")
                            if (siteLabel.isNotBlank()) append("（$siteLabel）")
                            append("的观看记录吗？")
                        },
                        color = TvTextSecondary,
                        fontSize = 15.sp,
                        lineHeight = 22.sp
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.End),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TvActionButton(
                            text = "取消",
                            fontSize = 16.sp,
                            contentPadding = PaddingValues(horizontal = 22.dp, vertical = 10.dp),
                            playFocusSound = dialogSoundReady,
                            onClick = restoreFocusOnCancel
                        )
                        TvActionButton(
                            text = "删除",
                            accent = true,
                            fontSize = 16.sp,
                            contentPadding = PaddingValues(horizontal = 22.dp, vertical = 10.dp),
                            focusRequester = deleteBtnFocusReq,
                            playFocusSound = dialogSoundReady,
                            onClick = {
                                val updated = repo.removeWatchHistoryItem(target.siteKey, target.vodId)
                                watchHistory = updated
                                pendingPostDeleteHistoryFocusIdx = if (updated.isEmpty()) {
                                    -2
                                } else {
                                    pendingDeleteHistoryIndex.coerceIn(0, updated.lastIndex)
                                }
                                pendingDeleteHistoryItem = null
                                Toast.makeText(context, "已删除「${target.vodName}」的观看记录", Toast.LENGTH_SHORT).show()
                            }
                        )
                    }
                }
            }
        }
    }

    // ==================== 观看历史弹窗 ====================
    if (showHistoryDialog) {
        AlertDialog(
            onDismissRequest = { showHistoryDialog = false },
            title = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("观看历史", fontWeight = FontWeight.Bold)
                    if (watchHistory.isNotEmpty()) {
                        TextButton(onClick = {
                            repo.clearWatchHistory()
                            watchHistory = emptyList()
                        }) {
                            Text("清空")
                        }
                    }
                }
            },
            text = {
                if (watchHistory.isEmpty()) {
                    Text("暂无观看记录", color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    val maxHistH = (LocalConfiguration.current.screenHeightDp * 0.55f).dp.coerceAtMost(320.dp)
                    LazyColumn(
                        modifier = Modifier
                            .isolatedVerticalBounce()
                            .heightIn(max = maxHistH),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(watchHistory) { h ->
                            Surface(
                                onClick = {
                                    showHistoryDialog = false
                                    openVodItem(
                                        VodItem(
                                            vodId = h.vodId,
                                            vodName = h.vodName,
                                            vodPic = h.vodPic,
                                            siteKey = h.siteKey,
                                            siteName = h.siteName
                                        ),
                                        resumeLine = h.lineIndex,
                                        resumeEp = h.episodeIndex,
                                        resumePosMs = h.positionMs
                                    )
                                },
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .width(42.dp)
                                            .height(56.dp)
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(Color.Black.copy(alpha = 0.25f))
                                    ) {
                                        TvBoxPosterImage(
                                            url = h.vodPic,
                                            contentDescription = h.vodName,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(h.vodName, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(
                                            "${h.siteName} · ${h.episodeName}",
                                            fontSize = 12.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showHistoryDialog = false }) { Text("关闭") }
            }
        )
    }

    // ==================== 手动搜索弹幕弹窗 ====================
    if (showSubtitleSearchDialog) {
        val curDetail = selectedDetail
        val curEpName = curDetail?.playLines?.getOrNull(currentLineIndex)?.episodes?.getOrNull(currentEpisodeIndex)?.name.orEmpty()
        val initSubQuery = if (curDetail?.item?.siteKey == "__openlist__") {
            curDetail.item.vodName.ifBlank { curEpName }
        } else {
            val base = curDetail?.item?.vodName.orEmpty()
            if (curEpName.isNotBlank() && !base.contains(curEpName, ignoreCase = true)) "$base $curEpName" else base
        }
        val currentVideoDurMs = runCatching {
            val d = sharedExoPlayer.duration
            if (d > 0L) d else 0L
        }.getOrDefault(0L)
        com.jaben.jtv.ui.components.TvSubtitleSearchDialog(
            initialQuery = com.jaben.jtv.data.TvBoxSubtitleManager.cleanSearchKeyword(initSubQuery),
            preferredLang = subtitleSettings.preferredLang,
            currentSubtitleName = currentSubtitleName,
            videoDurationMs = currentVideoDurMs,
            hasAssrtToken = subtitleSettings.assrtToken.isNotBlank(),
            onSearch = { q, l -> subtitleMgr.searchSubtitles(q, l, videoDurationMs = currentVideoDurMs) },
            onSelect = { item ->
                showSubtitleSearchDialog = false
                Toast.makeText(context, "正在加载字幕…", Toast.LENGTH_SHORT).show()
                scope.launch {
                    subtitleMgr.loadSubtitleCues(item)
                        .onSuccess { cues ->
                            subtitleCues = cues
                            currentSubtitleName = "${item.langLabel} · ${item.title}"
                            val liveDurMs = runCatching {
                                val d = sharedExoPlayer.duration
                                if (d > 0L) d else currentVideoDurMs
                            }.getOrDefault(currentVideoDurMs)
                            val autoOff = com.jaben.jtv.data.TvBoxSubtitleManager.computeAutoOffsetSec(
                                videoDurationMs = liveDurMs,
                                subtitleDurationMs = item.durationMs
                            )
                            var nextSettings = subtitleSettings.copy(enabled = true)
                            val toastMsg = when {
                                autoOff != null && autoOff != 0f -> {
                                    nextSettings = nextSettings.copy(offsetSec = autoOff)
                                    val curTitle = selectedDetail?.item?.vodName.orEmpty()
                                    if (curTitle.isNotBlank()) subtitleMgr.saveSeriesOffsetSec(curTitle, autoOff)
                                    val sign = if (autoOff > 0f) "+" else ""
                                    "字幕已加载（${cues.size} 条）· 自动校准偏移 ${sign}${autoOff}s"
                                }
                                autoOff == 0f && item.durationMs > 0L && liveDurMs > 0L -> {
                                    nextSettings = nextSettings.copy(offsetSec = 0f)
                                    val curTitle = selectedDetail?.item?.vodName.orEmpty()
                                    if (curTitle.isNotBlank()) subtitleMgr.saveSeriesOffsetSec(curTitle, 0f)
                                    "字幕已加载（${cues.size} 条）· 时长吻合"
                                }
                                item.durationMs > 0L && liveDurMs > 0L -> {
                                    val diffSec = kotlin.math.abs(liveDurMs - item.durationMs) / 1000L
                                    "字幕已加载（${cues.size} 条）· 片长差 ${diffSec}s，可进字幕设置微调"
                                }
                                else -> {
                                    val lastEnd = com.jaben.jtv.data.TvBoxSubtitleManager.formatDurationCompact(cues.lastOrNull()?.endMs ?: 0L)
                                    if (lastEnd.isNotBlank()) "字幕已加载（${cues.size} 条 · 末句 $lastEnd）"
                                    else "字幕已加载（${cues.size} 条）"
                                }
                            }
                            subtitleSettings = nextSettings
                            subtitleMgr.saveSettings(nextSettings)
                            val activeSubEpKey = subtitleMgr.buildCrossSiteEpisodeKey(
                                vodName = curDetail?.item?.vodName.orEmpty(),
                                epName = curEpName,
                                epIndex = currentEpisodeIndex
                            )
                            subtitleMgr.saveRememberedSubtitle(
                                epKey = activeSubEpKey,
                                displayName = currentSubtitleName,
                                item = item,
                                cues = cues,
                                offsetSec = nextSettings.offsetSec
                            )
                            Toast.makeText(context, toastMsg, Toast.LENGTH_LONG).show()
                        }
                        .onFailure { err ->
                            Toast.makeText(context, err.message ?: "字幕加载失败", Toast.LENGTH_SHORT).show()
                        }
                }
            },
            onClearSubtitle = {
                subtitleCues = emptyList()
                currentSubtitleName = ""
                val legacySubEpKey = "${curDetail?.item?.siteKey.orEmpty()}|${curDetail?.item?.vodName.orEmpty().trim()}|${curEpName.trim()}"
                val activeSubEpKey = subtitleMgr.buildCrossSiteEpisodeKey(
                    vodName = curDetail?.item?.vodName.orEmpty(),
                    epName = curEpName,
                    epIndex = currentEpisodeIndex
                )
                subtitleMgr.clearRememberedSubtitle(activeSubEpKey)
                subtitleMgr.clearRememberedSubtitle(legacySubEpKey)
                Toast.makeText(context, "已清除当前字幕", Toast.LENGTH_SHORT).show()
            },
            onOpenSettings = {
                showSubtitleSearchDialog = false
                showSubtitleSettingsDialog = true
            },
            onDismiss = { showSubtitleSearchDialog = false }
        )
    }

    if (showSubtitleSettingsDialog) {
        com.jaben.jtv.ui.components.TvSubtitleSettingsDialog(
            settings = subtitleSettings,
            onChange = { updated ->
                val oldOff = subtitleSettings.offsetSec
                subtitleSettings = updated
                subtitleMgr.saveSettings(updated)
                val curTitle = selectedDetail?.item?.vodName.orEmpty()
                if (curTitle.isNotBlank() && updated.offsetSec != oldOff) {
                    subtitleMgr.saveSeriesOffsetSec(curTitle, updated.offsetSec)
                    val curEpNameNow = selectedDetail?.playLines?.getOrNull(currentLineIndex)?.episodes?.getOrNull(currentEpisodeIndex)?.name.orEmpty()
                    val legacyKeyNow = "${selectedDetail?.item?.siteKey.orEmpty()}|${curTitle.trim()}|${curEpNameNow.trim()}"
                    val epKeyNow = subtitleMgr.buildCrossSiteEpisodeKey(curTitle, curEpNameNow, currentEpisodeIndex)
                    subtitleMgr.updateRememberedOffset(epKeyNow, updated.offsetSec)
                    subtitleMgr.updateRememberedOffset(legacyKeyNow, updated.offsetSec)
                }
            },
            onDismiss = { showSubtitleSettingsDialog = false },
            hasCues = subtitleCues.isNotEmpty(),
            onPrevCue = {
                if (subtitleCues.isNotEmpty()) {
                    val curPos = activeExoPlayer.currentPosition
                    val offsetMs = (subtitleSettings.offsetSec * 1000f).toLong()
                    val cuePos = curPos - offsetMs
                    val targetCue = subtitleCues.lastOrNull { it.startMs < cuePos - 450L }
                        ?: subtitleCues.first()
                    val newOffsetSec = (curPos - targetCue.startMs) / 1000f
                    val updated = subtitleSettings.copy(offsetSec = newOffsetSec)
                    subtitleSettings = updated
                    subtitleMgr.saveSettings(updated)
                    val curTitle = selectedDetail?.item?.vodName.orEmpty()
                    if (curTitle.isNotBlank()) {
                        subtitleMgr.saveSeriesOffsetSec(curTitle, newOffsetSec)
                        val curEpNameNow = selectedDetail?.playLines?.getOrNull(currentLineIndex)?.episodes?.getOrNull(currentEpisodeIndex)?.name.orEmpty()
                        val legacyKeyNow = "${selectedDetail?.item?.siteKey.orEmpty()}|${curTitle.trim()}|${curEpNameNow.trim()}"
                        val epKeyNow = subtitleMgr.buildCrossSiteEpisodeKey(curTitle, curEpNameNow, currentEpisodeIndex)
                        subtitleMgr.updateRememberedOffset(epKeyNow, newOffsetSec)
                        subtitleMgr.updateRememberedOffset(legacyKeyNow, newOffsetSec)
                    }
                }
            },
            onPickCueProgress = {
                if (subtitleCues.isNotEmpty()) {
                    showSubtitleCuePickerDialog = true
                }
            },
            onNextCue = {
                if (subtitleCues.isNotEmpty()) {
                    val curPos = activeExoPlayer.currentPosition
                    val offsetMs = (subtitleSettings.offsetSec * 1000f).toLong()
                    val cuePos = curPos - offsetMs
                    val targetCue = subtitleCues.firstOrNull { it.startMs > cuePos + 200L }
                    if (targetCue != null) {
                        val newOffsetSec = (curPos - targetCue.startMs) / 1000f
                        val updated = subtitleSettings.copy(offsetSec = newOffsetSec)
                        subtitleSettings = updated
                        subtitleMgr.saveSettings(updated)
                        val curTitle = selectedDetail?.item?.vodName.orEmpty()
                        if (curTitle.isNotBlank()) {
                            subtitleMgr.saveSeriesOffsetSec(curTitle, newOffsetSec)
                            val curEpNameNow = selectedDetail?.playLines?.getOrNull(currentLineIndex)?.episodes?.getOrNull(currentEpisodeIndex)?.name.orEmpty()
                            val legacyKeyNow = "${selectedDetail?.item?.siteKey.orEmpty()}|${curTitle.trim()}|${curEpNameNow.trim()}"
                            val epKeyNow = subtitleMgr.buildCrossSiteEpisodeKey(curTitle, curEpNameNow, currentEpisodeIndex)
                            subtitleMgr.updateRememberedOffset(epKeyNow, newOffsetSec)
                            subtitleMgr.updateRememberedOffset(legacyKeyNow, newOffsetSec)
                        }
                    }
                }
            }
        )
    }

    if (showSubtitleCuePickerDialog && subtitleCues.isNotEmpty()) {
        com.jaben.jtv.ui.components.TvSubtitleCuePickerDialog(
            cues = subtitleCues,
            currentOffsetSec = subtitleSettings.offsetSec,
            currentVideoPosMs = activeExoPlayer.currentPosition,
            onSelectCue = { targetCue ->
                val curPos = activeExoPlayer.currentPosition
                val newOffsetSec = (curPos - targetCue.startMs) / 1000f
                val updated = subtitleSettings.copy(offsetSec = newOffsetSec)
                subtitleSettings = updated
                subtitleMgr.saveSettings(updated)
                val curTitle = selectedDetail?.item?.vodName.orEmpty()
                if (curTitle.isNotBlank()) {
                    subtitleMgr.saveSeriesOffsetSec(curTitle, newOffsetSec)
                    val curEpNameNow = selectedDetail?.playLines?.getOrNull(currentLineIndex)?.episodes?.getOrNull(currentEpisodeIndex)?.name.orEmpty()
                    val legacyKeyNow = "${selectedDetail?.item?.siteKey.orEmpty()}|${curTitle.trim()}|${curEpNameNow.trim()}"
                    val epKeyNow = subtitleMgr.buildCrossSiteEpisodeKey(curTitle, curEpNameNow, currentEpisodeIndex)
                    subtitleMgr.updateRememberedOffset(epKeyNow, newOffsetSec)
                    subtitleMgr.updateRememberedOffset(legacyKeyNow, newOffsetSec)
                }
                showSubtitleCuePickerDialog = false
                val sign = if (newOffsetSec > 0f) "+" else ""
                Toast.makeText(
                    context,
                    "已对齐字幕偏移：${sign}${String.format(java.util.Locale.ROOT, "%.1f", newOffsetSec)}s",
                    Toast.LENGTH_SHORT
                ).show()
            },
            onDismiss = { showSubtitleCuePickerDialog = false }
        )
    }

    if (showDanmakuSearchDialog) {
        TvBoxDanmakuSearchDialog(
            initialKeyword = selectedDetail?.item?.vodName.orEmpty(),
            danmakuMgr = danmakuMgr,
            onDismiss = { showDanmakuSearchDialog = false },
            onEpisodeBound = { anime, ep, epIdx ->
                val curDetail = selectedDetail
                if (curDetail != null) {
                    val curEp = curDetail.playLines.getOrNull(currentLineIndex)?.episodes?.getOrNull(currentEpisodeIndex)
                    danmakuMgr.saveSeriesDanmakuBinding(
                        vodTitle = curDetail.item.vodName,
                        animeId = anime.animeId,
                        animeTitle = anime.title,
                        pickedDanmakuEpNum = ep.episodeNumber,
                        vodEpisodeName = curEp?.name.orEmpty(),
                        vodEpisodeIndex = currentEpisodeIndex,
                        pickedDanmakuEpIndex = epIdx,
                        pickedEpisodeId = ep.episodeId,
                        animeTypeDesc = anime.typeDesc,
                        animeEpisodeCount = anime.episodeCount
                    )
                }
            },
            onPicked = { label, comments ->
                danmakuLabel = label
                danmakuComments = comments
                val curDetail = selectedDetail
                if ((curDetail?.item?.siteKey == "__local__" || curDetail?.item?.siteKey == "__openlist__") && comments.isNotEmpty()) {
                    val ep = curDetail.playLines.getOrNull(currentLineIndex)?.episodes?.getOrNull(currentEpisodeIndex)
                    if (ep != null) {
                        val cleanVod = curDetail.item.vodName.replace(Regex("[\\/:*?\"<>|]"), "_").trim()
                        val cleanEp = ep.name.replace(Regex("[\\/:*?\"<>|]"), "_").trim()
                        val ext = ep.url.substringAfterLast('.', "mp4").substringBefore('?').lowercase().ifBlank { "mp4" }
                        danmakuMgr.saveLocalDanmaku("${cleanVod}_${cleanEp}.$ext", comments)
                        danmakuCacheVersion++
                    }
                }
                showDanmakuSearchDialog = false
                Toast.makeText(context, "已加载 ${comments.size} 条弹幕", Toast.LENGTH_SHORT).show()
            }
        )
    }

    // ==================== 弹幕外观设置弹窗 ====================
    if (showDanmakuStyleDialog) {
        val currentVodName = selectedDetail?.item?.vodName.orEmpty()
        val detectedIntroSec = remember(danmakuComments) {
            danmakuMgr.detectDanmakuIntroEndSec(danmakuComments)
        }
        TvBoxDanmakuStyleDialog(
            settings = danmakuSettings,
            seriesTitle = currentVodName,
            detectedIntroSec = detectedIntroSec,
            onChange = { updated ->
                danmakuSettings = updated
                danmakuMgr.saveSettings(updated.copy(offsetSec = 0f))
                if (currentVodName.isNotBlank()) {
                    danmakuMgr.saveSeriesOffsetSec(currentVodName, updated.offsetSec)
                }
            },
            onDismiss = { showDanmakuStyleDialog = false }
        )
    }
}

private val tvBoxSoftwareDecoderFlags = java.util.Collections.synchronizedMap(
    java.util.WeakHashMap<ExoPlayer, java.util.concurrent.atomic.AtomicBoolean>()
)

@kotlin.OptIn(UnstableApi::class, androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun TvBoxPlayerSection(
    exoPlayer: ExoPlayer,
    streamUrl: String,
    episodeKey: String = "",
    isSniffing: Boolean,
    initialSeekMs: Long,
    title: String,
    lanUrl: String = "",
    isFullscreen: Boolean,
    userPaused: Boolean = false,
    onUserPausedChange: (Boolean) -> Unit = {},
    forceNativePlayer: Boolean = false,
    onNativePlayerActivated: () -> Unit = {},
    danmakuComments: List<DanmakuComment>,
    danmakuSettings: DanmakuSettings,
    subtitleCues: List<com.jaben.jtv.data.SubtitleCue> = emptyList(),
    subtitleSettings: com.jaben.jtv.data.SubtitleSettings = com.jaben.jtv.data.SubtitleSettings(),
    onOpenSubtitleSearch: () -> Unit = {},
    onOpenSubtitleSettings: () -> Unit = {},
    danmakuLabel: String,
    isLoadingDanmaku: Boolean,
    onToggleFullscreen: () -> Unit,
    onToggleDanmaku: () -> Unit,
    onOpenDanmakuSearch: () -> Unit,
    onOpenDanmakuStyle: () -> Unit,
    onOpenSourcePicker: () -> Unit = {},
    onOpenEpisodePicker: (() -> Unit)? = null,
    onOpenDownloadDialog: () -> Unit = {},
    onOpenDownloader: () -> Unit = {},
    onLocalErrorFallback: (() -> Unit)? = null,
    onProbingStreamChange: ((Boolean) -> Unit)? = null,
    onSniffFallback: ((String) -> Unit)? = null,
    onNextEpisode: () -> Unit,
    suppressRootFocus: Boolean = false,
    playerPrefs: TvPlayerPrefsState = TvPlayerPrefsState(),
    onUpdatePlayerPrefs: (TvPlayerPrefsState) -> Unit = {},
    onOpenSkipSettings: () -> Unit = {},
    onPositionUpdate: (String, Long, Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()


    val isLocalMedia = streamUrl.startsWith("file://", ignoreCase = true) || streamUrl.startsWith("content://", ignoreCase = true)
    var isPlaying by remember { mutableStateOf(true) }
    var isBuffering by remember { mutableStateOf(true) }
    var currentPosMs by remember { mutableLongStateOf(0L) }
    var durationMs by remember { mutableLongStateOf(0L) }
    var playbackSpeed by remember { mutableFloatStateOf(playerPrefs.playbackSpeed.coerceIn(0.5f, 3.0f)) }
    var playerError by remember { mutableStateOf<String?>(null) }

    // 0=默认, 1=填充, 2=16:9, 3=4:3, 4=宽幅(21:9)
    var aspectModeIndex by remember { mutableIntStateOf(playerPrefs.aspectModeIndex.coerceIn(0, 4)) }
    LaunchedEffect(playerPrefs.aspectModeIndex) {
        val saved = playerPrefs.aspectModeIndex.coerceIn(0, 4)
        if (aspectModeIndex != saved) aspectModeIndex = saved
    }
    LaunchedEffect(playerPrefs.playbackSpeed) {
        val saved = playerPrefs.playbackSpeed.coerceIn(0.5f, 3.0f)
        if (playbackSpeed != saved) {
            playbackSpeed = saved
            runCatching { exoPlayer.setPlaybackSpeed(saved) }
        }
    }
    LaunchedEffect(exoPlayer, streamUrl) {
        val saved = playerPrefs.playbackSpeed.coerceIn(0.5f, 3.0f)
        if (saved != 1.0f) {
            runCatching { exoPlayer.setPlaybackSpeed(saved) }
        }
    }
    val aspectModeLabels = remember { listOf("默认", "填充", "16:9", "4:3", "宽幅") }
    val activeAspectLabel = aspectModeLabels.getOrElse(aspectModeIndex) { "默认" }
    var showControls by remember { mutableStateOf(true) }
    var controlTick by remember { mutableIntStateOf(0) }
    var lastControlFocusKey by remember { mutableStateOf("play_pause") }

    var longPressSeekMode by remember { mutableIntStateOf(0) }
    var wasPlayingBeforeLongPress by remember { mutableStateOf(true) }
    var lastTapTimeMs by remember { mutableLongStateOf(0L) }
    var lastTapZone by remember { mutableIntStateOf(0) }
    var pendingSingleTapJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    var adjustOverlayText by remember { mutableStateOf<String?>(null) }
    val audioManager = remember { context.getSystemService(android.content.Context.AUDIO_SERVICE) as android.media.AudioManager }

    LaunchedEffect(adjustOverlayText) {
        if (adjustOverlayText != null) {
            delay(750L)
            adjustOverlayText = null
        }
    }
    DisposableEffect(Unit) {
        onDispose {
            val act = context as? android.app.Activity
            act?.window?.let { w ->
                w.attributes = w.attributes.apply {
                    screenBrightness = android.view.WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
                }
            }
        }
    }
    var seekOverlaySide by remember { mutableIntStateOf(0) }
    var seekOverlayAccumSec by remember { mutableIntStateOf(0) }
    var seekOverlayTick by remember { mutableIntStateOf(0) }
    var centerToastText by remember { mutableStateOf<String?>(null) }
    var centerToastTick by remember { mutableIntStateOf(0) }
    var isHorizontalDragging by remember { mutableStateOf(false) }
    var dragSeekTargetMs by remember { mutableLongStateOf(0L) }
    var isBarSeeking by remember { mutableStateOf(false) }
    var barSliderRatio by remember { mutableFloatStateOf(0f) }
    var seekHoldUntilMs by remember { mutableLongStateOf(0L) }
    var useNativeMediaPlayer by remember(streamUrl) { mutableStateOf(forceNativePlayer) }
    LaunchedEffect(forceNativePlayer) {
        if (forceNativePlayer) useNativeMediaPlayer = true
    }
    var nativeMediaPlayer by remember { mutableStateOf<android.media.MediaPlayer?>(null) }
    var nativePrepared by remember { mutableStateOf(false) }
    var nativeVideoWidth by remember { mutableIntStateOf(0) }
    var nativeVideoHeight by remember { mutableIntStateOf(0) }
    var nativePendingSeekMs by remember { mutableLongStateOf(0L) }
    val latestOnPosUpdateImmediate by rememberUpdatedState(onPositionUpdate)
    val latestEpisodeKey by rememberUpdatedState(episodeKey)
    val latestOnNativeActivated by rememberUpdatedState(onNativePlayerActivated)
    val latestOnNextEpisode by rememberUpdatedState(onNextEpisode)
    val latestAutoPlayNext by rememberUpdatedState(playerPrefs.autoPlayNext)
    val speeds = remember { listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f) }
    fun doPlay() {
        if (useNativeMediaPlayer) {
            val mp = nativeMediaPlayer
            if (mp != null && nativePrepared) {
                runCatching { mp.start() }
                isPlaying = true
                isBuffering = false
            }
        } else {
            exoPlayer.playWhenReady = true
            exoPlayer.play()
        }
    }
    fun doPause() {
        val curPos = if (useNativeMediaPlayer) {
            val mp = nativeMediaPlayer
            if (mp != null && nativePrepared) runCatching { mp.currentPosition.toLong() }.getOrDefault(currentPosMs) else currentPosMs
        } else exoPlayer.currentPosition.coerceAtLeast(0L)
        if (curPos > 0L) latestOnPosUpdateImmediate(episodeKey, curPos, durationMs)
        if (useNativeMediaPlayer) {
            val mp = nativeMediaPlayer
            if (mp != null && nativePrepared) {
                runCatching { if (mp.isPlaying) mp.pause() }
            }
            isPlaying = false
        } else {
            exoPlayer.playWhenReady = false
            exoPlayer.pause()
        }
    }
    fun doSeekTo(ms: Long) {
        val safe = ms.coerceAtLeast(0L).let { if (durationMs > 0L) it.coerceAtMost(durationMs) else it }
        seekHoldUntilMs = System.currentTimeMillis() + 1_200L
        currentPosMs = safe
        if (durationMs > 0L) {
            barSliderRatio = (safe.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
        }
        if (safe > 0L) latestOnPosUpdateImmediate(episodeKey, safe, durationMs)
        if (useNativeMediaPlayer) {
            val mp = nativeMediaPlayer
            if (mp != null && nativePrepared) {
                runCatching {
                    if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                        mp.seekTo(safe, android.media.MediaPlayer.SEEK_CLOSEST)
                    } else {
                        mp.seekTo(safe.toInt())
                    }
                }
            } else {
                nativePendingSeekMs = safe
            }
        } else {
            exoPlayer.seekTo(safe)
        }
    }
    fun doSetSpeed(spd: Float) {
        if (useNativeMediaPlayer) {
            val mp = nativeMediaPlayer
            if (mp != null && nativePrepared) {
                runCatching { mp.playbackParams = mp.playbackParams.setSpeed(spd) }
            }
        } else {
            exoPlayer.setPlaybackSpeed(spd)
        }
    }
    fun currentPlaybackPosMs(): Long = if (useNativeMediaPlayer) {
        val mp = nativeMediaPlayer
        if (mp != null && nativePrepared) runCatching { mp.currentPosition.toLong() }.getOrDefault(currentPosMs) else currentPosMs
    } else {
        exoPlayer.currentPosition
    }
    fun isCurrentlyPlaying(): Boolean = if (useNativeMediaPlayer) {
        val mp = nativeMediaPlayer
        mp != null && nativePrepared && runCatching { mp.isPlaying }.getOrDefault(false)
    } else {
        exoPlayer.isPlaying
    }

    LaunchedEffect(seekOverlayTick) {
        if (seekOverlaySide != 0) {
            delay(900L)
            seekOverlaySide = 0
            seekOverlayAccumSec = 0
        }
    }

    LaunchedEffect(centerToastTick) {
        if (centerToastText != null) {
            delay(850L)
            centerToastText = null
        }
    }

    LaunchedEffect(longPressSeekMode) {
        if (longPressSeekMode == -1) {
            while (longPressSeekMode == -1) {
                val target = (currentPlaybackPosMs() - 300L).coerceAtLeast(0L)
                doSeekTo(target)
                currentPosMs = target
                delay(100L)
            }
        }
    }

    fun handleTapGesture(tapX: Float, widthPx: Float) {
        val now = System.currentTimeMillis()
        val zone = when {
            tapX < widthPx / 3f -> -1
            tapX > widthPx * 2f / 3f -> 1
            else -> 0
        }
        if (now - lastTapTimeMs <= 320L && lastTapZone == zone) {
            pendingSingleTapJob?.cancel()
            pendingSingleTapJob = null
            lastTapTimeMs = now
            if (zone == 0) {
                if (isCurrentlyPlaying()) {
                    onUserPausedChange(true)
                    doPause()
                    centerToastText = "已暂停"
                } else {
                    onUserPausedChange(false)
                    doPlay()
                    centerToastText = "继续播放"
                }
                centerToastTick++
            } else {
                val cur = currentPlaybackPosMs()
                val maxPos = if (durationMs > 0L) durationMs else (cur + 10_000L)
                val targetMs = (cur + zone * 10_000L).coerceIn(0L, maxPos)
                doSeekTo(targetMs)
                currentPosMs = targetMs
                seekOverlayAccumSec = if (seekOverlaySide == zone) seekOverlayAccumSec + 10 else 10
                seekOverlaySide = zone
                seekOverlayTick++
            }
        } else {
            lastTapTimeMs = now
            lastTapZone = zone
            pendingSingleTapJob?.cancel()
            pendingSingleTapJob = scope.launch {
                delay(260L)
                showControls = !showControls
                if (showControls) controlTick++
            }
        }
    }

    val latestLocalFallback by rememberUpdatedState(onLocalErrorFallback)
    val latestOnSniffFallback by rememberUpdatedState(onSniffFallback)
    val latestOnProbingChange by rememberUpdatedState(onProbingStreamChange)
    var forcedMimeType by remember(streamUrl) { mutableStateOf<String?>(null) }
    var lastAutoNextEpisodeKey by remember { mutableStateOf("") }
    var probedFailedUrl by remember(streamUrl) { mutableStateOf<String?>(null) }
    var lastPreparedMime by remember(streamUrl) { mutableStateOf<String?>(null) }
    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
                if (playing) isBuffering = false
            }
            override fun onPlaybackStateChanged(playbackState: Int) {
                isBuffering = playbackState == Player.STATE_BUFFERING && !exoPlayer.isPlaying
                if (playbackState == Player.STATE_ENDED && latestAutoPlayNext && !useNativeMediaPlayer && durationMs > 30_000L && currentPosMs > 15_000L) {
                    val curEpKey = latestEpisodeKey
                    if (curEpKey.isNotBlank() && lastAutoNextEpisodeKey != curEpKey) {
                        lastAutoNextEpisodeKey = curEpKey
                        latestOnPosUpdateImmediate(curEpKey, 0L, durationMs)
                        centerToastText = "即将自动播放下一集"
                        centerToastTick++
                        latestOnNextEpisode()
                    }
                }
            }
            override fun onPlayerError(error: PlaybackException) {
                val isDecoderFailure = error.errorCode == PlaybackException.ERROR_CODE_DECODING_FAILED ||
                    error.errorCode == PlaybackException.ERROR_CODE_DECODER_INIT_FAILED ||
                    error.errorCode == PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED ||
                    (error.message?.contains("Decoder failed", ignoreCase = true) == true) ||
                    (error.cause?.message?.contains("Decoder failed", ignoreCase = true) == true)
                val swFlag = tvBoxSoftwareDecoderFlags[exoPlayer]
                if (isDecoderFailure && swFlag != null && swFlag.compareAndSet(false, true)) {
                    playerError = null
                    isBuffering = true
                    val resumeMs = exoPlayer.currentPosition.coerceAtLeast(initialSeekMs)
                    exoPlayer.stop()
                    if (resumeMs > 0L) exoPlayer.seekTo(resumeMs)
                    exoPlayer.prepare()
                    exoPlayer.playWhenReady = !userPaused
                    return
                }
                val isAudioTrackFailure = error.errorCode == PlaybackException.ERROR_CODE_AUDIO_TRACK_INIT_FAILED ||
                    error.errorCode == PlaybackException.ERROR_CODE_AUDIO_TRACK_WRITE_FAILED ||
                    (error.message?.contains("AudioTrack", ignoreCase = true) == true) ||
                    (error.cause?.message?.contains("AudioTrack", ignoreCase = true) == true)
                isBuffering = false
                if ((isLocalMedia || isAudioTrackFailure) && !useNativeMediaPlayer && streamUrl.isNotBlank()) {
                    playerError = null
                    nativePendingSeekMs = currentPosMs.coerceAtLeast(initialSeekMs)
                    useNativeMediaPlayer = true
                    latestOnNativeActivated()
                    return
                }
                if (isLocalMedia && !useNativeMediaPlayer) {
                    playerError = null
                    nativePendingSeekMs = currentPosMs.coerceAtLeast(initialSeekMs)
                    useNativeMediaPlayer = true
                    latestOnNativeActivated()
                    return
                }
                if (isLocalMedia && latestLocalFallback != null) {
                    playerError = null
                    latestLocalFallback?.invoke()
                    return
                }
                val causeMsg = error.cause?.message?.takeIf { it.isNotBlank() }
                val baseMsg = error.localizedMessage ?: "视频播放失败"
                val rawErrMsg = "$baseMsg ${causeMsg.orEmpty()}"
                val isExtractorFailure = !isLocalMedia && (
                    error.errorCode == PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED ||
                        rawErrMsg.contains("None of the available extractors", ignoreCase = true) ||
                        rawErrMsg.contains("UnrecognizedInputFormatException", ignoreCase = true)
                    )
                if (isExtractorFailure && probedFailedUrl != streamUrl && streamUrl.startsWith("http", ignoreCase = true)) {
                    val targetUrl = streamUrl
                    probedFailedUrl = targetUrl
                    playerError = null
                    isBuffering = true
                    latestOnProbingChange?.invoke(true)
                    scope.launch(Dispatchers.IO) {
                        val probe = runCatching {
                            val hdrs = tvBoxActivePlayHeaders.get()
                            val client = okhttp3.OkHttpClient.Builder()
                                .connectTimeout(4, java.util.concurrent.TimeUnit.SECONDS)
                                .readTimeout(4, java.util.concurrent.TimeUnit.SECONDS)
                                .followRedirects(true)
                                .build()
                            val reqBuilder = okhttp3.Request.Builder()
                                .url(targetUrl)
                                .header("Range", "bytes=0-2047")
                            hdrs.forEach { (k, v) ->
                                if (k.isNotBlank() && v.isNotBlank()) reqBuilder.header(k, v)
                            }
                            client.newCall(reqBuilder.build()).execute().use { resp ->
                                val ct = resp.header("Content-Type").orEmpty().lowercase(Locale.ROOT)
                                val bytes = resp.body?.source()?.let { src ->
                                    src.request(2048)
                                    val buf = src.buffer.clone()
                                    val len = buf.size.coerceAtMost(2048L).toInt()
                                    buf.readUtf8(len.toLong())
                                }.orEmpty()
                                ct to bytes
                            }
                        }.getOrNull()
                        withContext(Dispatchers.Main) {
                            latestOnProbingChange?.invoke(false)
                            if (streamUrl != targetUrl) return@withContext
                            val ct = probe?.first.orEmpty()
                            val head = probe?.second?.trimStart().orEmpty()
                            when {
                                (ct.contains("mpegurl") || head.startsWith("#EXTM3U")) && forcedMimeType != androidx.media3.common.MimeTypes.APPLICATION_M3U8 -> {
                                    forcedMimeType = androidx.media3.common.MimeTypes.APPLICATION_M3U8
                                }
                                (ct.contains("dash+xml") || head.contains("<MPD", ignoreCase = true)) && forcedMimeType != androidx.media3.common.MimeTypes.APPLICATION_MPD -> {
                                    forcedMimeType = androidx.media3.common.MimeTypes.APPLICATION_MPD
                                }
                                (ct.contains("text/html") || head.startsWith("<!doctype", ignoreCase = true) || head.startsWith("<html", ignoreCase = true) || head.contains("<script", ignoreCase = true)) && latestOnSniffFallback != null -> {
                                    latestOnSniffFallback?.invoke(targetUrl)
                                }
                                else -> {
                                    isBuffering = false
                                    playerError = "该片源格式不支持或已失效，请切换其他片源"
                                }
                            }
                        }
                    }
                    return
                }
                playerError = if (isExtractorFailure) {
                    "该片源格式不支持或已失效，请切换其他片源"
                } else if (causeMsg != null && !baseMsg.contains(causeMsg)) {
                    "$baseMsg ($causeMsg)"
                } else {
                    baseMsg
                }
            }
        }
        exoPlayer.addListener(listener)
        onDispose {
            exoPlayer.removeListener(listener)
        }
    }

    val latestUserPaused by rememberUpdatedState(userPaused)
    val latestInitialSeekMs by rememberUpdatedState(initialSeekMs)
    val latestOnPosForDispose by rememberUpdatedState(onPositionUpdate)
    val lifecycleOwnerPlayer = LocalLifecycleOwner.current
    val latestOnUserPausedChange by rememberUpdatedState(onUserPausedChange)

    LaunchedEffect(streamUrl) {
        tvBoxSoftwareDecoderFlags[exoPlayer]?.set(false)
    }
    var prevUserPausedProp by remember { mutableStateOf(userPaused) }
    LaunchedEffect(userPaused) {
        if (prevUserPausedProp != userPaused) {
            prevUserPausedProp = userPaused
            if (streamUrl.isNotBlank()) {
                if (userPaused) {
                    if (useNativeMediaPlayer) {
                        if (nativePrepared && nativeMediaPlayer?.isPlaying == true) doPause()
                    } else if (exoPlayer.playWhenReady) {
                        doPause()
                    }
                } else {
                    if (useNativeMediaPlayer) {
                        if (nativePrepared && nativeMediaPlayer?.isPlaying != true) doPlay()
                    } else if (!exoPlayer.playWhenReady) {
                        doPlay()
                    }
                }
            }
        }
    }

    DisposableEffect(useNativeMediaPlayer, streamUrl) {
        if (!useNativeMediaPlayer || streamUrl.isBlank()) {
            onDispose { }
        } else {
            runCatching {
                exoPlayer.playWhenReady = false
                exoPlayer.stop()
                exoPlayer.clearMediaItems()
            }
            isBuffering = true
            nativePrepared = false
            val resumeAtMs = if (nativePendingSeekMs > 0L) nativePendingSeekMs else currentPosMs.coerceAtLeast(initialSeekMs)
            val mp = android.media.MediaPlayer()
            nativeMediaPlayer = mp
            runCatching {
                mp.setAudioAttributes(
                    android.media.AudioAttributes.Builder()
                        .setUsage(android.media.AudioAttributes.USAGE_MEDIA)
                        .setContentType(android.media.AudioAttributes.CONTENT_TYPE_MOVIE)
                        .build()
                )
                val hdrs = tvBoxActivePlayHeaders.get()
                if (hdrs.isNotEmpty()) mp.setDataSource(context, android.net.Uri.parse(streamUrl), hdrs)
                else mp.setDataSource(context, android.net.Uri.parse(streamUrl))
                mp.setOnVideoSizeChangedListener { _, w, h ->
                    if (w > 0 && h > 0) {
                        nativeVideoWidth = w
                        nativeVideoHeight = h
                    }
                }
                mp.setOnPreparedListener { preparedMp ->
                    nativePrepared = true
                    isBuffering = false
                    durationMs = runCatching { preparedMp.duration.toLong().coerceAtLeast(0L) }.getOrDefault(0L)
                    if (resumeAtMs > 0L) {
                        runCatching {
                            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                                preparedMp.seekTo(resumeAtMs, android.media.MediaPlayer.SEEK_CLOSEST)
                            } else {
                                preparedMp.seekTo(resumeAtMs.toInt())
                            }
                        }
                        currentPosMs = resumeAtMs
                    }
                    if (playbackSpeed != 1.0f) {
                        runCatching { preparedMp.playbackParams = preparedMp.playbackParams.setSpeed(playbackSpeed) }
                    }
                    if (!latestUserPaused) {
                        runCatching { preparedMp.start() }
                        isPlaying = true
                    }
                }
                mp.setOnCompletionListener {
                    isPlaying = false
                    isBuffering = false
                }
                mp.setOnErrorListener { _, _, _ ->
                    isBuffering = false
                    isPlaying = false
                    if (latestLocalFallback != null) {
                        latestLocalFallback?.invoke()
                    } else {
                        playerError = "本地视频播放失败"
                    }
                    true
                }
                mp.prepareAsync()
            }.onFailure {
                isBuffering = false
                if (latestLocalFallback != null) {
                    latestLocalFallback?.invoke()
                } else {
                    playerError = "本地视频打开失败"
                }
            }
            val boundNativeEpKey = episodeKey
            onDispose {
                val cur = if (nativePrepared) runCatching { mp.currentPosition.toLong() }.getOrDefault(currentPosMs) else currentPosMs
                if (cur > 0L && boundNativeEpKey == latestEpisodeKey) latestOnPosUpdateImmediate(boundNativeEpKey, cur, durationMs)
                nativePrepared = false
                nativeMediaPlayer = null
                runCatching { mp.stop() }
                runCatching { mp.release() }
            }
        }
    }

    LaunchedEffect(exoPlayer, streamUrl, isLocalMedia, forcedMimeType) {
        playerError = null
        if (streamUrl.isNotBlank() && !useNativeMediaPlayer) {
            val currentUri = runCatching { exoPlayer.currentMediaItem?.localConfiguration?.uri?.toString() }.getOrNull()
            val targetMime = forcedMimeType ?: when {
                streamUrl.startsWith("data:application/dash+xml", ignoreCase = true) ||
                    streamUrl.substringBefore('?').endsWith(".mpd", ignoreCase = true) ||
                    streamUrl.contains(".mpd", ignoreCase = true) -> androidx.media3.common.MimeTypes.APPLICATION_MPD
                streamUrl.substringBefore('?').endsWith(".m3u8", ignoreCase = true) ||
                    streamUrl.contains(".m3u8?", ignoreCase = true) ||
                    streamUrl.contains("/m3u8", ignoreCase = true) -> androidx.media3.common.MimeTypes.APPLICATION_M3U8
                else -> null
            }
            if (currentUri != streamUrl || (forcedMimeType != null && lastPreparedMime != forcedMimeType)) {
                lastPreparedMime = targetMime
                durationMs = 0L
                barSliderRatio = 0f
                currentPosMs = initialSeekMs.coerceAtLeast(0L)
                val savedSpeed = playerPrefs.playbackSpeed.coerceIn(0.5f, 3.0f)
                playbackSpeed = savedSpeed
                longPressSeekMode = 0
                runCatching {
                    exoPlayer.setPlaybackSpeed(savedSpeed)
                    exoPlayer.volume = 1.0f
                    val mediaItemBuilder = MediaItem.Builder().setUri(android.net.Uri.parse(streamUrl))
                    if (targetMime != null) {
                        mediaItemBuilder.setMimeType(targetMime)
                    }
                    val startPosMs = initialSeekMs.coerceAtLeast(0L)
                    exoPlayer.setMediaItem(mediaItemBuilder.build(), startPosMs)
                    exoPlayer.prepare()
                    exoPlayer.playWhenReady = !userPaused
                    if (!userPaused) exoPlayer.play()
                }.onFailure { err ->
                    playerError = err.message ?: "播放器初始化失败"
                }
            } else if (!userPaused && !runCatching { exoPlayer.isPlaying }.getOrDefault(false)) {
                runCatching {
                    exoPlayer.playWhenReady = true
                    exoPlayer.play()
                }
            }
        }
    }

    var mediaStartedPlayingAtMs by remember(episodeKey, streamUrl) { mutableLongStateOf(0L) }
    val latestOnPositionUpdate by rememberUpdatedState(onPositionUpdate)
    val latestStreamUrl by rememberUpdatedState(streamUrl)
    DisposableEffect(lifecycleOwnerPlayer, episodeKey, streamUrl, isLocalMedia) {
        val boundEpisodeKey = episodeKey
        val boundStreamUrl = streamUrl
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE || event == Lifecycle.Event.ON_STOP) {
                val uriMatches = useNativeMediaPlayer || (boundStreamUrl.isNotBlank() && runCatching { exoPlayer.currentMediaItem?.localConfiguration?.uri?.toString() }.getOrNull() == boundStreamUrl)
                val stateOk = useNativeMediaPlayer || runCatching { exoPlayer.playbackState == Player.STATE_READY || exoPlayer.playbackState == Player.STATE_BUFFERING }.getOrDefault(false)
                val pos = if (uriMatches && stateOk) currentPlaybackPosMs() else 0L
                val sanePos = pos > 3_000L && (latestInitialSeekMs <= 0L || kotlin.math.abs(pos - latestInitialSeekMs) <= 15_000L || pos > latestInitialSeekMs || mediaStartedPlayingAtMs > 0L)
                if (sanePos && boundEpisodeKey == latestEpisodeKey) latestOnPositionUpdate(boundEpisodeKey, pos, durationMs)
                latestOnUserPausedChange(true)
                runCatching {
                    if (useNativeMediaPlayer) {
                        nativeMediaPlayer?.let { if (nativePrepared && it.isPlaying) it.pause() }
                    } else {
                        exoPlayer.playWhenReady = false
                        exoPlayer.pause()
                    }
                }
                isPlaying = false
            }
        }
        lifecycleOwnerPlayer.lifecycle.addObserver(observer)
        onDispose {
            // 仅在真正退出播放器（episodeKey 未切换）且底层播放器仍承载当前剧集时才保存进度，防止换集瞬间把上一集 40 分钟进度写入下一集
            val uriMatches = useNativeMediaPlayer || (boundStreamUrl.isNotBlank() && runCatching { exoPlayer.currentMediaItem?.localConfiguration?.uri?.toString() }.getOrNull() == boundStreamUrl)
            val stateOk = useNativeMediaPlayer || runCatching { exoPlayer.playbackState == Player.STATE_READY || exoPlayer.playbackState == Player.STATE_BUFFERING }.getOrDefault(false)
            if (boundEpisodeKey == latestEpisodeKey && uriMatches && stateOk) {
                val pos = currentPlaybackPosMs()
                val sanePos = pos > 3_000L && (latestInitialSeekMs <= 0L || kotlin.math.abs(pos - latestInitialSeekMs) <= 15_000L || pos > latestInitialSeekMs || mediaStartedPlayingAtMs > 0L)
                if (sanePos) latestOnPositionUpdate(boundEpisodeKey, pos, durationMs)
            }
            lifecycleOwnerPlayer.lifecycle.removeObserver(observer)
        }
    }


    var isCurrentMediaBound by remember(episodeKey, streamUrl) { mutableStateOf(false) }
    LaunchedEffect(exoPlayer, episodeKey, streamUrl, isLocalMedia, useNativeMediaPlayer) {
        val boundEpisodeKey = episodeKey
        var lastSaved = 0L
        var localStallTicks = 0
        var initialSeekSanitized = false
        durationMs = 0L
        barSliderRatio = 0f
        isCurrentMediaBound = false
        mediaStartedPlayingAtMs = 0L
        while (true) {
            val mediaBound = if (useNativeMediaPlayer) {
                nativeMediaPlayer != null && nativePrepared
            } else {
                streamUrl.isNotBlank() &&
                    runCatching { exoPlayer.currentMediaItem?.localConfiguration?.uri?.toString() }.getOrNull() == streamUrl &&
                    runCatching { exoPlayer.playbackState != Player.STATE_IDLE }.getOrDefault(false)
            }
            if (useNativeMediaPlayer) {
                val mp = nativeMediaPlayer
                val holdActive = System.currentTimeMillis() < seekHoldUntilMs
                if (mediaBound && !isBarSeeking && !isHorizontalDragging && !holdActive && mp != null) {
                    val pos = runCatching { mp.currentPosition.toLong().coerceAtLeast(0L) }.getOrDefault(currentPosMs)
                    val dur = runCatching { mp.duration.toLong().coerceAtLeast(0L) }.getOrDefault(durationMs)
                    currentPosMs = pos
                    if (dur > 0L) durationMs = dur
                    barSliderRatio = if (durationMs > 0L) (pos.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f
                }
                val npPlaying = mediaBound && mp != null && runCatching { mp.isPlaying }.getOrDefault(false)
                isPlaying = npPlaying
                isBuffering = !nativePrepared
            } else {
                val holdActive = System.currentTimeMillis() < seekHoldUntilMs
                val exoPos = runCatching { exoPlayer.currentPosition.coerceAtLeast(0L) }.getOrDefault(currentPosMs)
                val exoDur = runCatching { exoPlayer.duration.coerceAtLeast(0L) }.getOrDefault(durationMs)
                val exoState = runCatching { exoPlayer.playbackState }.getOrDefault(Player.STATE_IDLE)
                val exoPlaying = runCatching { exoPlayer.isPlaying }.getOrDefault(false)
                if (mediaBound && !isBarSeeking && !isHorizontalDragging && !holdActive) {
                    currentPosMs = exoPos
                    durationMs = exoDur
                    barSliderRatio = if (exoDur > 0L) (exoPos.toFloat() / exoDur.toFloat()).coerceIn(0f, 1f) else 0f
                }
                if (mediaBound && !latestUserPaused && !exoPlaying && exoState == Player.STATE_READY && !isSniffing && !isBarSeeking && !isHorizontalDragging) {
                    runCatching {
                        exoPlayer.playWhenReady = true
                        exoPlayer.play()
                    }
                }
                isPlaying = mediaBound && exoPlaying
                isBuffering = !mediaBound || (exoState == Player.STATE_BUFFERING && !isPlaying)
                if (isLocalMedia && isBuffering && !latestUserPaused && !isBarSeeking && !isHorizontalDragging && streamUrl.isNotBlank()) {
                    localStallTicks++
                    if (localStallTicks >= 12) {
                        localStallTicks = 0
                        nativePendingSeekMs = currentPosMs.coerceAtLeast(initialSeekMs)
                        useNativeMediaPlayer = true
                        latestOnNativeActivated()
                    }
                } else {
                    localStallTicks = 0
                }
            }
            isCurrentMediaBound = mediaBound
            // 自愈机制：若历史断点超出本集时长或已落入片尾最后 20 秒内（含旧版本跨集污染残留），自动归零从头播放并清除坏断点
            if (mediaBound && !initialSeekSanitized && durationMs > 30_000L) {
                initialSeekSanitized = true
                if (latestInitialSeekMs > 0L && (latestInitialSeekMs >= durationMs - 20_000L || currentPosMs >= durationMs - 20_000L)) {
                    runCatching {
                        if (useNativeMediaPlayer) {
                            nativeMediaPlayer?.seekTo(0)
                        } else {
                            exoPlayer.seekTo(0L)
                            exoPlayer.playWhenReady = !latestUserPaused
                            if (!latestUserPaused) exoPlayer.play()
                        }
                    }
                    currentPosMs = 0L
                    barSliderRatio = 0f
                    lastSaved = 0L
                    if (boundEpisodeKey == latestEpisodeKey) {
                        latestOnPositionUpdate(boundEpisodeKey, 0L, durationMs)
                    }
                }
            }
            if (mediaBound && isPlaying && durationMs > 30_000L && mediaStartedPlayingAtMs == 0L) {
                mediaStartedPlayingAtMs = System.currentTimeMillis()
            }
            if (mediaBound && isPlaying && boundEpisodeKey == latestEpisodeKey && kotlin.math.abs(currentPosMs - lastSaved) >= 5_000L) {
                lastSaved = currentPosMs
                latestOnPositionUpdate(boundEpisodeKey, currentPosMs, durationMs)
            }
            delay(if (showControls || (danmakuSettings.enabled && danmakuComments.isNotEmpty())) 250L else 500L)
        }
    }

    LaunchedEffect(showControls, isPlaying, isBarSeeking, isHorizontalDragging, controlTick) {
        if (showControls && isPlaying && !isBarSeeking && !isHorizontalDragging) {
            delay(4_500L)
            showControls = false
        }
    }

    var introSkippedForUrl by remember(episodeKey, streamUrl) { mutableStateOf(false) }
    var outroTriggeredForUrl by remember(episodeKey, streamUrl) { mutableStateOf(false) }
    LaunchedEffect(episodeKey, streamUrl, durationMs, playerPrefs.skipIntroSec, playerPrefs.skipOutroSec, playerPrefs.autoPlayNext, isPlaying) {
        if (streamUrl.isBlank()) return@LaunchedEffect
        val boundEpKey = episodeKey
        while (true) {
            if (!introSkippedForUrl && isCurrentMediaBound && playerPrefs.skipIntroSec > 0 && initialSeekMs == 0L && durationMs > (playerPrefs.skipIntroSec * 1000L + 15_000L)) {
                introSkippedForUrl = true
                val target = playerPrefs.skipIntroSec * 1000L
                if (currentPosMs < target) {
                    doSeekTo(target)
                    centerToastText = "已跳过片头 ${playerPrefs.skipIntroSec}s"
                    centerToastTick++
                }
            }
            val playedForMs = if (mediaStartedPlayingAtMs > 0L) (System.currentTimeMillis() - mediaStartedPlayingAtMs) else 0L
            if (!outroTriggeredForUrl && isCurrentMediaBound && isPlaying && playerPrefs.autoPlayNext && durationMs > 30_000L && playedForMs >= 5_000L) {
                val remaining = durationMs - currentPosMs
                val outroThreshold = if (playerPrefs.skipOutroSec > 0) playerPrefs.skipOutroSec * 1000L else 1_200L
                if (currentPosMs > 15_000L && remaining in 0L..outroThreshold) {
                    outroTriggeredForUrl = true
                    if (boundEpKey == latestEpisodeKey && lastAutoNextEpisodeKey != boundEpKey) {
                        lastAutoNextEpisodeKey = boundEpKey
                        latestOnPositionUpdate(boundEpKey, 0L, durationMs)
                        centerToastText = "即将自动播放下一集"
                        centerToastTick++
                        latestOnNextEpisode()
                    }
                    break
                }
            }
            if (!isPlaying) break
            kotlinx.coroutines.delay(500L)
        }
    }

    LaunchedEffect(playerPrefs.preferSoftwareDecoder, exoPlayer) {
        if (playerPrefs.preferSoftwareDecoder) {
            tvBoxSoftwareDecoderFlags[exoPlayer]?.set(true)
        }
    }

    var dpadHoldTargetMs by remember { mutableStateOf<Long?>(null) }
    val fsRootFocus = remember { FocusRequester() }
    LaunchedEffect(isFullscreen, showControls, suppressRootFocus) {
        if (isFullscreen && !showControls && !suppressRootFocus) {
            kotlinx.coroutines.delay(40L)
            runCatching { fsRootFocus.requestFocus() }
        }
    }

    Box(
        modifier = modifier
            .background(Color.Black)
            .clipToBounds()
            .then(
                if (isFullscreen) {
                    Modifier
                        .focusRequester(fsRootFocus)
                        .focusable()
                        .onPreviewKeyEvent { ev ->
                            val code = ev.nativeKeyEvent.keyCode
                            if (ev.type == KeyEventType.KeyDown) {
                                when (code) {
                                    android.view.KeyEvent.KEYCODE_DPAD_UP,
                                    android.view.KeyEvent.KEYCODE_DPAD_DOWN,
                                    android.view.KeyEvent.KEYCODE_MENU -> {
                                        if (!showControls) {
                                            showControls = true
                                            controlTick++
                                            return@onPreviewKeyEvent true
                                        }
                                    }
                                    android.view.KeyEvent.KEYCODE_DPAD_LEFT,
                                    android.view.KeyEvent.KEYCODE_DPAD_RIGHT -> {
                                        if (!showControls) {
                                            val dir = if (code == android.view.KeyEvent.KEYCODE_DPAD_RIGHT) 1 else -1
                                            val repeat = ev.nativeKeyEvent.repeatCount
                                            // 单按 10 秒；长按按持续次数阶梯加速：15s -> 30s -> 60s -> 120s
                                            val stepMs = when {
                                                repeat == 0 -> 10_000L
                                                repeat <= 4 -> 15_000L
                                                repeat <= 10 -> 30_000L
                                                repeat <= 18 -> 60_000L
                                                else -> 120_000L
                                            }
                                            val basePos = if (repeat > 0) (dpadHoldTargetMs ?: currentPlaybackPosMs()) else currentPlaybackPosMs()
                                            val maxPos = if (durationMs > 0L) durationMs else (basePos + stepMs)
                                            val target = (basePos + dir * stepMs).coerceIn(0L, maxPos)
                                            if (repeat == 0) {
                                                dpadHoldTargetMs = null
                                                doSeekTo(target)
                                            } else {
                                                dpadHoldTargetMs = target
                                            }
                                            currentPosMs = target
                                            val stepSec = (stepMs / 1000L).toInt()
                                            seekOverlayAccumSec = if (seekOverlaySide == dir) seekOverlayAccumSec + stepSec else stepSec
                                            seekOverlaySide = dir
                                            seekOverlayTick++
                                            return@onPreviewKeyEvent true
                                        }
                                    }
                                    android.view.KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE,
                                    android.view.KeyEvent.KEYCODE_SPACE -> {
                                        if (isCurrentlyPlaying()) {
                                            onUserPausedChange(true)
                                            doPause()
                                            centerToastText = "已暂停"
                                        } else {
                                            onUserPausedChange(false)
                                            doPlay()
                                            centerToastText = "继续播放"
                                        }
                                        centerToastTick++
                                        return@onPreviewKeyEvent true
                                    }
                                }
                            } else if (ev.type == KeyEventType.KeyUp) {
                                if (!showControls && (code == android.view.KeyEvent.KEYCODE_DPAD_LEFT || code == android.view.KeyEvent.KEYCODE_DPAD_RIGHT)) {
                                    val pending = dpadHoldTargetMs
                                    if (pending != null) {
                                        dpadHoldTargetMs = null
                                        doSeekTo(pending)
                                        currentPosMs = pending
                                        return@onPreviewKeyEvent true
                                    }
                                }
                                if (!showControls && isDpadConfirmKey(code)) {
                                    if (isCurrentlyPlaying()) {
                                        onUserPausedChange(true)
                                        doPause()
                                        centerToastText = "已暂停"
                                    } else {
                                        onUserPausedChange(false)
                                        doPlay()
                                        centerToastText = "继续播放"
                                    }
                                    centerToastTick++
                                    return@onPreviewKeyEvent true
                                }
                                if (code == android.view.KeyEvent.KEYCODE_BACK && showControls) {
                                    showControls = false
                                    return@onPreviewKeyEvent true
                                }
                            }
                            false
                        }
                } else Modifier
            ),
        contentAlignment = Alignment.Center
    ) {
        val forcedAspectRatio: Float? = when (aspectModeIndex) {
            2 -> 16f / 9f
            3 -> 4f / 3f
            4 -> 21f / 9f
            else -> null
        }
        val activeResizeMode = when (aspectModeIndex) {
            1 -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
            2, 3, 4 -> AspectRatioFrameLayout.RESIZE_MODE_FILL
            else -> AspectRatioFrameLayout.RESIZE_MODE_FIT
        }
        if (useNativeMediaPlayer) {
            BoxWithConstraints(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                val boxW = maxWidth
                val boxH = maxHeight
                val videoRatio = if (nativeVideoWidth > 0 && nativeVideoHeight > 0) {
                    nativeVideoWidth.toFloat() / nativeVideoHeight.toFloat()
                } else {
                    16f / 9f
                }
                val boxRatio = if (boxH.value > 0f) boxW.value / boxH.value else 16f / 9f
                val targetRatio = forcedAspectRatio ?: videoRatio
                val videoModifier = if (aspectModeIndex == 1) {
                    if (targetRatio > boxRatio) {
                        Modifier.fillMaxHeight().aspectRatio(targetRatio)
                    } else {
                        Modifier.fillMaxWidth().aspectRatio(targetRatio)
                    }
                } else {
                    if (targetRatio > boxRatio) {
                        Modifier.fillMaxWidth().aspectRatio(targetRatio)
                    } else {
                        Modifier.fillMaxHeight().aspectRatio(targetRatio)
                    }
                }
                AndroidView(
                    factory = { ctx ->
                        android.view.TextureView(ctx).apply {
                            keepScreenOn = true
                            isOpaque = false
                            surfaceTextureListener = object : android.view.TextureView.SurfaceTextureListener {
                                override fun onSurfaceTextureAvailable(st: android.graphics.SurfaceTexture, width: Int, height: Int) {
                                    runCatching { nativeMediaPlayer?.setSurface(android.view.Surface(st)) }
                                }
                                override fun onSurfaceTextureSizeChanged(st: android.graphics.SurfaceTexture, width: Int, height: Int) {}
                                override fun onSurfaceTextureDestroyed(st: android.graphics.SurfaceTexture): Boolean {
                                    runCatching { nativeMediaPlayer?.setSurface(null) }
                                    return true
                                }
                                override fun onSurfaceTextureUpdated(st: android.graphics.SurfaceTexture) {}
                            }
                        }
                    },
                    update = { tv ->
                        val mp = nativeMediaPlayer
                        val st = tv.surfaceTexture
                        if (tv.isAvailable && st != null && mp != null && tv.tag !== mp) {
                            tv.tag = mp
                            runCatching { mp.setSurface(android.view.Surface(st)) }
                        }
                    },
                    modifier = videoModifier
                )
            }
        } else {
            BoxWithConstraints(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                val boxRatio = if (maxHeight.value > 0f) maxWidth.value / maxHeight.value else 16f / 9f
                val exoViewModifier = if (forcedAspectRatio != null) {
                    if (forcedAspectRatio > boxRatio) {
                        Modifier.fillMaxWidth().aspectRatio(forcedAspectRatio)
                    } else {
                        Modifier.fillMaxHeight().aspectRatio(forcedAspectRatio)
                    }
                } else {
                    Modifier.fillMaxSize()
                }
                AndroidView(
                    factory = { ctx ->
                        (android.view.LayoutInflater.from(ctx)
                            .inflate(com.jaben.jtv.R.layout.tv_texture_player_view, null, false) as PlayerView).apply {
                            player = exoPlayer
                            useController = false
                            resizeMode = activeResizeMode
                            keepScreenOn = true
                            setShutterBackgroundColor(android.graphics.Color.TRANSPARENT)
                            setKeepContentOnPlayerReset(true)
                            setBackgroundColor(android.graphics.Color.TRANSPARENT)
                            layoutParams = ViewGroup.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT
                            )
                        }
                    },
                    update = { pv ->
                        if (pv.player !== exoPlayer) pv.player = exoPlayer
                        if (pv.resizeMode != activeResizeMode) {
                            pv.resizeMode = activeResizeMode
                            pv.requestLayout()
                        }
                    },
                    modifier = exoViewModifier
                )
            }
        }

        if (danmakuSettings.enabled && danmakuComments.isNotEmpty()) {
            TvBoxDanmakuOverlay(
                comments = danmakuComments,
                positionProvider = {
                    if (!useNativeMediaPlayer) runCatching { exoPlayer.currentPosition.coerceAtLeast(0L) }.getOrDefault(currentPosMs)
                    else currentPosMs
                },
                settings = danmakuSettings,
                isPlaying = isPlaying && !isBuffering,
                playbackSpeed = if (longPressSeekMode > 0) 3.0f else if (longPressSeekMode < 0) -3.0f else playbackSpeed,
                modifier = Modifier.fillMaxSize()
            )
        }

        if (subtitleSettings.enabled && subtitleCues.isNotEmpty()) {
            val activeSubPos = if (!useNativeMediaPlayer) {
                runCatching { exoPlayer.currentPosition.coerceAtLeast(0L) }.getOrDefault(currentPosMs)
            } else currentPosMs
            val activeSubText = com.jaben.jtv.data.TvBoxSubtitleManager.activeCueText(
                cues = subtitleCues,
                positionMs = activeSubPos,
                offsetSec = subtitleSettings.offsetSec
            )
            com.jaben.jtv.ui.components.TvSubtitleOverlay(
                text = activeSubText,
                settings = subtitleSettings,
                isFullscreen = isFullscreen,
                modifier = Modifier.fillMaxSize()
            )
        }

        if (isFullscreen && playerPrefs.showClockOverlay) {
            var clockText by remember {
                mutableStateOf(java.text.SimpleDateFormat("HH:mm", Locale.getDefault()).format(java.util.Date()))
            }
            LaunchedEffect(Unit) {
                while (true) {
                    clockText = java.text.SimpleDateFormat("HH:mm", Locale.getDefault()).format(java.util.Date())
                    kotlinx.coroutines.delay(15_000L)
                }
            }
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = Color.Black.copy(alpha = 0.16f),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(
                        top = 18.dp,
                        end = if (showControls && lanUrl.isNotBlank()) 128.dp else 24.dp
                    )
            ) {
                TvSingleLineText(
                    text = clockText,
                    color = Color.White.copy(alpha = 0.90f),
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                )
            }
        }

        if (isFullscreen && playerPrefs.showMiniProgressOverlay && (durationMs > 0L || currentPosMs > 0L)) {
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = Color.Black.copy(alpha = 0.16f),
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(
                        start = 24.dp,
                        top = if (showControls) 76.dp else 18.dp
                    )
            ) {
                TvSingleLineText(
                    text = "${formatMs(currentPosMs)} / ${formatMs(durationMs)}",
                    color = Color.White.copy(alpha = 0.90f),
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                )
            }
        }

        if (isSniffing || (streamUrl.isBlank() && playerError == null)) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    CircularProgressIndicator(color = Color.White, modifier = Modifier.size(28.dp), strokeWidth = 2.5.dp)
                    Text("正在解析播放地址...", color = Color.White, fontSize = 12.sp)
                }
            }
        }

        if (longPressSeekMode != 0) {
            Surface(
                shape = RoundedCornerShape(50),
                color = Color.Black.copy(alpha = 0.72f),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = if (isFullscreen) 46.dp else 14.dp)
            ) {
                Text(
                    text = if (longPressSeekMode < 0) "◀◀ 3x 快退中" else "▶▶ 3x 快进中",
                    color = Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                )
            }
        }

        if (isHorizontalDragging) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = Color.Black.copy(alpha = 0.74f),
                modifier = Modifier.align(Alignment.Center)
            ) {
                Text(
                    text = "${formatMs(dragSeekTargetMs)} / ${formatMs(durationMs)}",
                    color = Color.White,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                )
            }
        } else if (centerToastText != null) {
            Surface(
                shape = RoundedCornerShape(50),
                color = Color.Black.copy(alpha = 0.70f),
                modifier = Modifier.align(Alignment.Center)
            ) {
                Text(
                    text = centerToastText!!,
                    color = Color.White,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                )
            }
        }

        if (seekOverlaySide != 0) {
            Surface(
                shape = RoundedCornerShape(50),
                color = Color.Black.copy(alpha = 0.68f),
                modifier = Modifier
                    .align(if (seekOverlaySide < 0) Alignment.CenterStart else Alignment.CenterEnd)
                    .padding(horizontal = if (isFullscreen) 44.dp else 16.dp)
            ) {
                val accumLabel = if (seekOverlayAccumSec >= 60) {
                    val m = seekOverlayAccumSec / 60
                    val sec = seekOverlayAccumSec % 60
                    if (sec == 0) "${m}分" else "${m}分${sec}秒"
                } else {
                    "${seekOverlayAccumSec}秒"
                }
                Text(
                    text = if (seekOverlaySide < 0) "<< $accumLabel" else "$accumLabel >>",
                    color = Color.White,
                    fontSize = if (isFullscreen) 14.sp else 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }
            if (isFullscreen && !showControls) {
                val seekFraction = if (durationMs > 0L) (currentPosMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color.Black.copy(alpha = 0.68f),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(horizontal = 42.dp, vertical = 22.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(6.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(Color.White.copy(alpha = 0.24f))
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(seekFraction)
                                    .fillMaxHeight()
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(if (TvIsDarkTheme) TvFocusBorderColor else Color(0xFF38BDF8))
                            )
                        }
                        TvSingleLineText(
                            text = "${formatMs(currentPosMs)} / ${formatMs(durationMs)}",
                            color = Color.White,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }

        adjustOverlayText?.let { tip ->
            Surface(
                color = Color.Black.copy(alpha = 0.72f),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.align(Alignment.Center)
            ) {
                Text(
                    text = tip,
                    color = Color.White,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                )
            }
        }

        playerError?.let { err ->
            Box(modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.65f)), contentAlignment = Alignment.Center) {
                Text("播放出错：$err", color = Color.White, fontSize = 13.sp, modifier = Modifier.padding(16.dp))
            }
        }

        val latestDurationMs by rememberUpdatedState(durationMs)
        val latestPlaybackSpeed by rememberUpdatedState(playbackSpeed)
        val latestDoPlay by rememberUpdatedState { doPlay() }
        val latestDoPause by rememberUpdatedState { doPause() }
        val latestDoSeekTo by rememberUpdatedState { ms: Long -> doSeekTo(ms) }
        val latestDoSetSpeed by rememberUpdatedState { spd: Float -> doSetSpeed(spd) }
        val latestCurrentPlaybackPosMs by rememberUpdatedState { currentPlaybackPosMs() }
        val latestIsCurrentlyPlaying by rememberUpdatedState { isCurrentlyPlaying() }
        val latestHandleTapGesture by rememberUpdatedState { x: Float, w: Float -> handleTapGesture(x, w) }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(streamUrl, isLocalMedia, isFullscreen) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val boxW = size.width.toFloat().coerceAtLeast(1f)
                        val side = if (down.position.x < boxW / 2f) -1 else 1
                        val boxH = size.height.toFloat().coerceAtLeast(1f)
                        var longPressed = false
                        var movedHorizontally = false
                        var movedVertically = false
                        var totalDx = 0f
                        var totalDy = 0f
                        val startPosMs = latestCurrentPlaybackPosMs().coerceAtLeast(0L)
                        val act = context as? android.app.Activity
                        val startBrightness = act?.window?.attributes?.screenBrightness?.takeIf { it >= 0f }
                            ?: runCatching {
                                android.provider.Settings.System.getInt(
                                    context.contentResolver,
                                    android.provider.Settings.System.SCREEN_BRIGHTNESS
                                ) / 255f
                            }.getOrDefault(0.5f)
                        val maxVol = audioManager.getStreamMaxVolume(android.media.AudioManager.STREAM_MUSIC).coerceAtLeast(1)
                        val startVolRatio = audioManager.getStreamVolume(android.media.AudioManager.STREAM_MUSIC).toFloat() / maxVol.toFloat()

                        val lpJob = scope.launch {
                            delay(350L)
                            if (!movedHorizontally && !movedVertically) {
                                longPressed = true
                                wasPlayingBeforeLongPress = latestIsCurrentlyPlaying()
                                longPressSeekMode = side
                                if (side > 0) {
                                    latestDoPlay()
                                    latestDoSetSpeed(3.0f)
                                } else {
                                    latestDoPause()
                                }
                            }
                        }

                        var gestureEndedNormally = false
                        try {
                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull { it.id == down.id } ?: event.changes.firstOrNull()
                                if (change == null || !change.pressed) {
                                    gestureEndedNormally = true
                                    break
                                }
                                val delta = change.position - change.previousPosition
                                totalDx += delta.x
                                totalDy += delta.y
                                if (!longPressed && !movedHorizontally && !movedVertically) {
                                    if (kotlin.math.abs(totalDx) > 18f && kotlin.math.abs(totalDx) > kotlin.math.abs(totalDy)) {
                                        movedHorizontally = true
                                        lpJob.cancel()
                                        isHorizontalDragging = true
                                    } else if (kotlin.math.abs(totalDy) > 20f && kotlin.math.abs(totalDy) > kotlin.math.abs(totalDx)) {
                                        movedVertically = true
                                        lpJob.cancel()
                                    }
                                }
                                if (movedHorizontally) {
                                    change.consume()
                                    val dur = latestDurationMs
                                    val spanMs = if (dur > 0L) dur else 120_000L
                                    val deltaMs = ((totalDx / boxW) * spanMs * 0.65f).toLong()
                                    val maxPos = if (dur > 0L) dur else (startPosMs + 120_000L)
                                    dragSeekTargetMs = (startPosMs + deltaMs).coerceIn(0L, maxPos)
                                    currentPosMs = dragSeekTargetMs
                                    if (dur > 0L) {
                                        barSliderRatio = (dragSeekTargetMs.toFloat() / dur.toFloat()).coerceIn(0f, 1f)
                                    }
                                } else if (movedVertically) {
                                    change.consume()
                                    val ratioDelta = -totalDy / (boxH * 0.65f)
                                    if (side < 0) {
                                        val newBri = (startBrightness + ratioDelta).coerceIn(0.02f, 1.0f)
                                        act?.window?.let { w ->
                                            w.attributes = w.attributes.apply { screenBrightness = newBri }
                                        }
                                        adjustOverlayText = "亮度 ${(newBri * 100f).toInt()}%"
                                    } else {
                                        val newRatio = (startVolRatio + ratioDelta).coerceIn(0f, 1f)
                                        val targetVol = kotlin.math.round(newRatio * maxVol).toInt().coerceIn(0, maxVol)
                                        audioManager.setStreamVolume(android.media.AudioManager.STREAM_MUSIC, targetVol, 0)
                                        adjustOverlayText = "音量 ${(newRatio * 100f).toInt()}%"
                                    }
                                }
                            }
                        } finally {
                            lpJob.cancel()
                            if (longPressed) {
                                longPressSeekMode = 0
                                latestDoSetSpeed(latestPlaybackSpeed)
                                if (wasPlayingBeforeLongPress) latestDoPlay() else latestDoPause()
                            } else if (movedHorizontally) {
                                latestDoSeekTo(dragSeekTargetMs)
                                currentPosMs = dragSeekTargetMs
                                isHorizontalDragging = false
                            } else if (gestureEndedNormally && !movedVertically) {
                                latestHandleTapGesture(down.position.x, boxW)
                            }
                        }
                    }
                }
        )

        if (isFullscreen && showControls) {
            TvFullscreenControlBar(
                title = title,
                lanUrl = lanUrl,
                isPlaying = isPlaying,
                progressProvider = { currentPosMs to durationMs },
                danmakuEnabled = danmakuSettings.enabled,
                playbackSpeed = playbackSpeed,
                aspectLabel = activeAspectLabel,
                hasEpisodePicker = onOpenEpisodePicker != null,
                isLocalMedia = isLocalMedia,
                playerPrefs = playerPrefs,
                onTogglePlayPause = {
                    controlTick++
                    if (isCurrentlyPlaying()) {
                        onUserPausedChange(true)
                        doPause()
                    } else {
                        onUserPausedChange(false)
                        doPlay()
                    }
                },
                onNextEpisode = { controlTick++; onNextEpisode() },
                onOpenEpisodePicker = { showControls = false; onOpenEpisodePicker?.invoke() },
                onOpenSourcePicker = { showControls = false; onOpenSourcePicker() },
                onToggleDanmaku = { controlTick++; onToggleDanmaku() },
                onOpenDanmakuSearch = { showControls = false; onOpenDanmakuSearch() },
                onOpenDanmakuStyle = { showControls = false; onOpenDanmakuStyle() },
                onOpenSubtitleSearch = { showControls = false; onOpenSubtitleSearch() },
                onOpenSubtitleSettings = { showControls = false; onOpenSubtitleSettings() },
                onCycleSpeed = {
                    controlTick++
                    val idx = speeds.indexOfFirst { kotlin.math.abs(it - playbackSpeed) < 0.05f }.let { if (it < 0) 2 else it }
                    val next = speeds[(idx + 1) % speeds.size]
                    playbackSpeed = next
                    doSetSpeed(next)
                    onUpdatePlayerPrefs(playerPrefs.copy(playbackSpeed = next))
                },
                onCycleAspect = {
                    controlTick++
                    val next = (aspectModeIndex + 1) % aspectModeLabels.size
                    aspectModeIndex = next
                    onUpdatePlayerPrefs(playerPrefs.copy(aspectModeIndex = next))
                },
                onToggleShowClock = {
                    controlTick++
                    onUpdatePlayerPrefs(playerPrefs.copy(showClockOverlay = !playerPrefs.showClockOverlay))
                },
                onToggleShowMiniProgress = {
                    controlTick++
                    onUpdatePlayerPrefs(playerPrefs.copy(showMiniProgressOverlay = !playerPrefs.showMiniProgressOverlay))
                },
                onOpenSkipSettings = {
                    showControls = false
                    onOpenSkipSettings()
                },
                onOpenDownloadDialog = { showControls = false; onOpenDownloadDialog() },
                lastFocusedControlKey = lastControlFocusKey,
                onControlFocusedKey = { lastControlFocusKey = it },
                onExitFullscreen = { onToggleFullscreen() },
                onAnyControlFocused = { controlTick++ },
                formatTime = ::formatMs
            )
        } else if (false && showControls) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color.Black.copy(alpha = 0.62f),
                                Color.Transparent,
                                Color.Black.copy(alpha = 0.72f)
                            )
                        )
                    )
                    .then(if (isFullscreen) Modifier.statusBarsPadding().navigationBarsPadding() else Modifier)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { controlTick++ }
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        if (isFullscreen) {
                            IconButton(
                                onClick = {
                                    controlTick++
                                    onToggleFullscreen()
                                },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                    contentDescription = "退出全屏",
                                    tint = Color.White,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(2.dp))
                        }
                        Text(
                            text = title,
                            color = Color.White,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        TextButton(onClick = { controlTick++; onOpenDanmakuSearch() }) {
                            Text(
                                text = when {
                                    isLoadingDanmaku -> "匹配弹幕中..."
                                    danmakuComments.isNotEmpty() -> {
                                        val epTag = danmakuLabel.substringAfter(" · ", "").trim().take(10)
                                        if (epTag.isNotEmpty()) "搜弹幕($epTag·${danmakuComments.size})" else "搜弹幕(${danmakuComments.size})"
                                    }
                                    else -> "搜弹幕"
                                },
                                color = Color.White,
                                fontSize = 11.5.sp,
                                maxLines = 1
                            )
                        }
                        IconButton(onClick = { controlTick++; onToggleDanmaku() }, modifier = Modifier.size(32.dp)) {
                            Icon(
                                imageVector = Icons.Rounded.Subtitles,
                                contentDescription = "弹幕开关",
                                tint = if (danmakuSettings.enabled) Color(0xFF38BDF8) else Color.White.copy(alpha = 0.5f),
                                modifier = Modifier.size(19.dp)
                            )
                        }
                        IconButton(onClick = { controlTick++; onOpenDanmakuStyle() }, modifier = Modifier.size(32.dp)) {
                            Icon(Icons.Rounded.Settings, contentDescription = "弹幕设置", tint = Color.White, modifier = Modifier.size(18.dp))
                        }
                    }
                }

                if (!isSniffing && streamUrl.isNotBlank() && playerError == null && !isHorizontalDragging && centerToastText == null) {
                    IconButton(
                        onClick = {
                            controlTick++
                            if (isCurrentlyPlaying()) {
                                onUserPausedChange(true)
                                doPause()
                            } else {
                                onUserPausedChange(false)
                                doPlay()
                            }
                        },
                        modifier = Modifier
                            .align(Alignment.Center)
                            .size(if (isFullscreen) 56.dp else 42.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.5f))
                    ) {
                        if (isBuffering && !isPlaying && !userPaused) {
                            CircularProgressIndicator(
                                color = Color.White,
                                strokeWidth = 2.5.dp,
                                modifier = Modifier.size(if (isFullscreen) 26.dp else 20.dp)
                            )
                        } else {
                            Icon(
                                imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = if (isPlaying) "暂停" else "播放",
                                tint = Color.White,
                                modifier = Modifier.size(if (isFullscreen) 32.dp else 24.dp)
                            )
                        }
                    }
                }

                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { controlTick++ }
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    if (durationMs > 0L) {
                        TvBoxSlimSeekBar(
                            value = barSliderRatio,
                            onValueChange = { frac ->
                                isBarSeeking = true
                                controlTick++
                                barSliderRatio = frac
                                currentPosMs = (frac * durationMs).toLong()
                            },
                            onValueChangeFinished = {
                                doSeekTo((barSliderRatio * durationMs).toLong())
                                isBarSeeking = false
                                controlTick++
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.weight(1f, fill = false)
                        ) {
                            IconButton(
                                onClick = {
                                    controlTick++
                                    if (isCurrentlyPlaying()) {
                                        onUserPausedChange(true)
                                        doPause()
                                    } else {
                                        onUserPausedChange(false)
                                        doPlay()
                                    }
                                },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(
                                    imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                    contentDescription = "播放/暂停",
                                    tint = Color.White,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            IconButton(onClick = { controlTick++; onNextEpisode() }, modifier = Modifier.size(30.dp)) {
                                Icon(Icons.Rounded.SkipNext, contentDescription = "下一集", tint = Color.White, modifier = Modifier.size(20.dp))
                            }
                            Text(
                                text = "${formatMs(currentPosMs)}/${formatMs(durationMs)}",
                                color = Color.White,
                                fontSize = 10.5.sp,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            if (!isLocalMedia) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(30.dp)
                                        .clip(CircleShape)
                                        .combinedClickable(
                                            onClick = {
                                                controlTick++
                                                onOpenDownloadDialog()
                                            },
                                            onLongClick = {
                                                controlTick++
                                                onOpenDownloader()
                                            }
                                        )
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Download,
                                        contentDescription = "下载集数（长按进入下载管理）",
                                        tint = Color.White,
                                        modifier = Modifier.size(17.dp)
                                    )
                                }
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .height(30.dp)
                                        .clip(RoundedCornerShape(6.dp))
                                        .clickable {
                                            controlTick++
                                            onOpenSourcePicker()
                                        }
                                        .padding(horizontal = 6.dp)
                                ) {
                                    Text("换源", color = Color.White, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
                                }
                            }
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .height(30.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable {
                                        controlTick++
                                        val next = (aspectModeIndex + 1) % aspectModeLabels.size
                                        aspectModeIndex = next
                                        onUpdatePlayerPrefs(playerPrefs.copy(aspectModeIndex = next))
                                    }
                                    .padding(horizontal = 6.dp)
                            ) {
                                Text(activeAspectLabel, color = Color.White, fontSize = 11.5.sp, maxLines = 1, softWrap = false)
                            }
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .height(30.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable {
                                        controlTick++
                                        val idx = speeds.indexOfFirst { kotlin.math.abs(it - playbackSpeed) < 0.05f }.let { if (it < 0) 2 else it }
                                        val next = speeds[(idx + 1) % speeds.size]
                                        playbackSpeed = next
                                        exoPlayer.setPlaybackSpeed(next)
                                        onUpdatePlayerPrefs(playerPrefs.copy(playbackSpeed = next))
                                    }
                                    .padding(horizontal = 6.dp)
                            ) {
                                val speedLabel = if (playbackSpeed == 1.0f) "1x" else "${playbackSpeed}x"
                                Text(speedLabel, color = Color.White, fontSize = 11.5.sp, maxLines = 1, softWrap = false)
                            }
                            if (isFullscreen && onOpenEpisodePicker != null) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .height(30.dp)
                                        .clip(RoundedCornerShape(6.dp))
                                        .clickable {
                                            controlTick++
                                            onOpenEpisodePicker()
                                        }
                                        .padding(horizontal = 6.dp)
                                ) {
                                    Text("选集", color = Color.White, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
                                }
                            }
                            IconButton(onClick = { controlTick++; onToggleFullscreen() }, modifier = Modifier.size(32.dp)) {
                                Icon(
                                    imageVector = if (isFullscreen) Icons.Rounded.FullscreenExit else Icons.Rounded.Fullscreen,
                                    contentDescription = "全屏切换",
                                    tint = Color.White,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                        }
                    }
                }
            }
        } else if (!isFullscreen) {
            if (durationMs > 0L || currentPosMs > 0L) {
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = Color.Black.copy(alpha = 0.62f),
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(10.dp)
                ) {
                    TvSingleLineText(
                        text = "${formatMs(currentPosMs)} / ${formatMs(durationMs)}",
                        color = Color.White,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }
        }

        if (!isSniffing && streamUrl.isNotBlank() && isBuffering && !isPlaying && !userPaused && playerError == null) {
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.56f)),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(
                    color = Color.White,
                    strokeWidth = 2.8.dp,
                    modifier = Modifier.size(24.dp)
                )
            }
        }
    }
}

@Composable
private fun TvBoxSlimSeekBar(
    value: Float,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: () -> Unit,
    modifier: Modifier = Modifier
) {
    var barWidthPx by remember { mutableFloatStateOf(1f) }
    var isDragging by remember { mutableStateOf(false) }
    val density = LocalDensity.current

    Box(
        modifier = modifier
            .height(14.dp)
            .onSizeChanged { barWidthPx = it.width.toFloat().coerceAtLeast(1f) }
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()
                    isDragging = true
                    onValueChange((down.position.x / barWidthPx).coerceIn(0f, 1f))
                    do {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull() ?: break
                        if (change.pressed) {
                            change.consume()
                            onValueChange((change.position.x / barWidthPx).coerceIn(0f, 1f))
                        }
                    } while (event.changes.any { it.pressed })
                    isDragging = false
                    onValueChangeFinished()
                }
            },
        contentAlignment = Alignment.CenterStart
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(if (isDragging) 3.5.dp else 2.2.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(Color.White.copy(alpha = 0.28f))
        )
        Box(
            modifier = Modifier
                .fillMaxWidth(value.coerceIn(0f, 1f))
                .height(if (isDragging) 3.5.dp else 2.2.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(Color(0xFF38BDF8))
        )
        val thumbSize = if (isDragging) 10.dp else 6.5.dp
        val thumbOffsetPx = ((barWidthPx - with(density) { thumbSize.toPx() }) * value.coerceIn(0f, 1f))
            .coerceAtLeast(0f)
        Box(
            modifier = Modifier
                .offset { IntOffset(thumbOffsetPx.roundToInt(), 0) }
                .size(thumbSize)
                .clip(CircleShape)
                .background(Color.White)
        )
    }
}

private class TvDanmakuRenderView(context: android.content.Context) : android.view.View(context), android.view.Choreographer.FrameCallback {
    var comments: List<DanmakuComment> = emptyList()
    var assignedTracks: IntArray = IntArray(0)
    var widths: FloatArray = FloatArray(0)
    var spawnTimes: FloatArray = FloatArray(0)
    var settings: DanmakuSettings = DanmakuSettings()
    var positionProvider: () -> Long = { 0L }
    var isPlaying: Boolean = true
    var playbackSpeed: Float = 1.0f
    var fontPx: Float = 40f
    var lineHeightPx: Float = 56f
    var scrollDuration: Float = 7.0f
    var fixedDuration: Float = 4.0f
    var maxTracks: Int = 8
    var padPx: Int = 4
    var bmpHeightPx: Int = 48
    var textBaseY: Float = 36f
    var textBitmapCache: android.util.LruCache<Int, Bitmap>? = null
    var onSizeUpdated: ((Float, Float) -> Unit)? = null

    private val bitmapPaint = android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG)
    private val fillPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        typeface = android.graphics.Typeface.DEFAULT_BOLD
        style = android.graphics.Paint.Style.FILL
    }
    private val strokePaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        typeface = android.graphics.Typeface.DEFAULT_BOLD
        style = android.graphics.Paint.Style.STROKE
        strokeJoin = android.graphics.Paint.Join.ROUND
    }
    private val activeIndices = ArrayList<Int>(128)
    private val activeSet = HashSet<Int>(128)

    fun updateComments(newComments: List<DanmakuComment>) {
        if (comments !== newComments) {
            comments = newComments
            activeIndices.clear()
            activeSet.clear()
            lastFrameNs = 0L
            lastSyncNs = 0L
            smoothPosMsD = positionProvider().toDouble().coerceAtLeast(0.0)
            invalidate()
        }
    }

    @Volatile
    var smoothPosMsD: Double = 0.0
    private var lastFrameNs: Long = 0L
    private var lastSyncNs: Long = 0L
    private var frameLoopActive: Boolean = false

    fun syncClockNow() {
        smoothPosMsD = positionProvider().toDouble().coerceAtLeast(0.0)
        lastFrameNs = 0L
        lastSyncNs = 0L
        invalidate()
    }

    fun updateLoopState() {
        val shouldRun = isAttachedToWindow && (isPlaying || playbackSpeed < 0f)
        if (shouldRun && !frameLoopActive) {
            frameLoopActive = true
            lastFrameNs = 0L
            smoothPosMsD = positionProvider().toDouble().coerceAtLeast(0.0)
            android.view.Choreographer.getInstance().postFrameCallback(this)
        } else if (!shouldRun && frameLoopActive) {
            frameLoopActive = false
            android.view.Choreographer.getInstance().removeFrameCallback(this)
            smoothPosMsD = positionProvider().toDouble().coerceAtLeast(0.0)
            invalidate()
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        updateLoopState()
    }

    override fun onDetachedFromWindow() {
        frameLoopActive = false
        android.view.Choreographer.getInstance().removeFrameCallback(this)
        super.onDetachedFromWindow()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        onSizeUpdated?.invoke(w.toFloat(), h.toFloat())
    }

    override fun doFrame(frameTimeNanos: Long) {
        if (!frameLoopActive) return
        if (lastFrameNs == 0L) {
            lastFrameNs = frameTimeNanos
            lastSyncNs = frameTimeNanos
        } else {
            val dtMs = ((frameTimeNanos - lastFrameNs) / 1_000_000.0).coerceIn(0.0, 120.0)
            lastFrameNs = frameTimeNanos
            var nextPos = (smoothPosMsD + dtMs * playbackSpeed).coerceAtLeast(0.0)
            // 每 250ms 校准一次播放器时钟，避免每帧高频跨线程查询 ExoPlayer.currentPosition
            if (frameTimeNanos - lastSyncNs >= 250_000_000L) {
                lastSyncNs = frameTimeNanos
                val playerPos = positionProvider().toDouble()
                val drift = playerPos - nextPos
                val absDrift = kotlin.math.abs(drift)
                if (absDrift > 1500.0) {
                    nextPos = playerPos
                } else if (absDrift > 650.0) {
                    nextPos += drift * 0.05
                }
            }
            smoothPosMsD = nextPos
        }
        if (comments.isNotEmpty() && assignedTracks.size == comments.size) {
            invalidate()
        }
        android.view.Choreographer.getInstance().postFrameCallback(this)
    }

    override fun onDraw(canvas: android.graphics.Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f || comments.isEmpty() || assignedTracks.size != comments.size || spawnTimes.size != comments.size) return

        val curSec = (smoothPosMsD / 1000.0).toFloat() + settings.offsetSec
        val effectiveMaxCount = if (settings.maxCount > 0) settings.maxCount else (maxTracks * 6).coerceIn(48, 120)

        val minT = curSec - maxOf(scrollDuration, fixedDuration) - 4.0f
        var l = 0
        var r = comments.size
        while (l < r) {
            val m = (l + r) ushr 1
            if (comments[m].timeSec < minT) l = m + 1 else r = m
        }

        var hiL = l
        var hiR = comments.size
        while (hiL < hiR) {
            val m = (hiL + hiR) ushr 1
            if (comments[m].timeSec <= curSec + 0.1f) hiL = m + 1 else hiR = m
        }
        val endIdx = hiL - 1

        var writePos = 0
        for (k in 0 until activeIndices.size) {
            val idx = activeIndices[k]
            if (idx !in comments.indices || assignedTracks[idx] < 0) {
                activeSet.remove(idx)
                continue
            }
            val c = comments[idx]
            val maxAge = if (c.mode == 4 || c.mode == 5) fixedDuration else scrollDuration
            val age = curSec - spawnTimes[idx]
            if (age in 0f..maxAge) {
                activeIndices[writePos++] = idx
            } else {
                activeSet.remove(idx)
                textBitmapCache?.remove(idx)
            }
        }
        while (activeIndices.size > writePos) {
            activeIndices.removeAt(activeIndices.size - 1)
        }

        val maxSpawnPerFrame = if (settings.maxCount > 0) {
            (effectiveMaxCount / 4).coerceIn(4, 8)
        } else {
            maxTracks.coerceIn(4, 10)
        }
        if (endIdx >= l) {
            var i = endIdx
            var spawnedThisFrame = 0
            while (i >= l && activeIndices.size < effectiveMaxCount && spawnedThisFrame < maxSpawnPerFrame) {
                if (assignedTracks[i] >= 0 && !activeSet.contains(i)) {
                    val c = comments[i]
                    val isFixed = (c.mode == 4 || c.mode == 5)
                    val entryWindow = if (isFixed) 1.2f else 2.2f
                    val age = curSec - spawnTimes[i]
                    if (age in 0f..entryWindow) {
                        activeSet.add(i)
                        activeIndices.add(i)
                        spawnedThisFrame++
                    }
                }
                i--
            }
        }

        if (activeIndices.isEmpty()) return

        val alphaInt = (255 * settings.opacity).toInt().coerceIn(0, 255)
        val strokeAlpha = (210 * settings.opacity).toInt().coerceIn(0, 255)
        bitmapPaint.alpha = alphaInt
        fillPaint.textSize = fontPx
        strokePaint.textSize = fontPx
        strokePaint.strokeWidth = (fontPx * 0.11f).coerceIn(2.2f, 4.2f)

        val totalSpan = w + 32f
        val cache = textBitmapCache
        var createdThisFrame = 0
        for (k in 0 until activeIndices.size) {
            val idx = activeIndices[k]
            val track = assignedTracks[idx]
            val c = comments[idx]
            val age = curSec - spawnTimes[idx]
            val tw = widths[idx]
            var cachedBmp = cache?.get(idx)
            if (cachedBmp == null && cache != null && createdThisFrame < 2 && tw > 0f && tw < 2000f) {
                createdThisFrame++
                val bw = (tw + padPx * 2f).toInt().coerceIn(8, 2048)
                cachedBmp = runCatching {
                    Bitmap.createBitmap(bw, bmpHeightPx, Bitmap.Config.ARGB_8888).also { bmp ->
                        val cnv = android.graphics.Canvas(bmp)
                        strokePaint.color = 0xD2000000.toInt()
                        fillPaint.color = (c.colorInt and 0x00FFFFFF) or (0xFF shl 24)
                        cnv.drawText(c.text, padPx.toFloat(), textBaseY, strokePaint)
                        cnv.drawText(c.text, padPx.toFloat(), textBaseY, fillPaint)
                    }
                }.getOrNull()
                if (cachedBmp != null) {
                    cache.put(idx, cachedBmp)
                }
            }
            val x = when (c.mode) {
                4, 5 -> (w - tw) * 0.5f
                else -> {
                    val progress = (age / scrollDuration).coerceIn(0f, 1f)
                    w - progress * (totalSpan + tw)
                }
            }
            if (cachedBmp != null) {
                val topY = when (c.mode) {
                    4 -> h - track * lineHeightPx - bmpHeightPx - 4f
                    else -> track * lineHeightPx + 4f
                }
                canvas.drawBitmap(cachedBmp, x - padPx, topY, bitmapPaint)
            } else {
                strokePaint.color = strokeAlpha shl 24
                fillPaint.color = (c.colorInt and 0x00FFFFFF) or (alphaInt shl 24)
                val y = when (c.mode) {
                    4 -> h - track * lineHeightPx - 16f
                    else -> track * lineHeightPx + fontPx + 8f
                }
                canvas.drawText(c.text, x, y, strokePaint)
                canvas.drawText(c.text, x, y, fillPaint)
            }
        }
    }
}

@Composable
fun TvBoxDanmakuOverlay(
    comments: List<DanmakuComment>,
    positionProvider: () -> Long,
    settings: DanmakuSettings,
    modifier: Modifier = Modifier,
    isPlaying: Boolean = true,
    playbackSpeed: Float = 1.0f
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val latestPosProvider by rememberUpdatedState(positionProvider)

    val fontPx = with(density) { settings.fontSizeSp.sp.toPx() }
    val lineHeightPx = with(density) { (settings.fontSizeSp + 8f).sp.toPx() }
    val fillPaintForMetrics = remember(fontPx) {
        android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            textSize = fontPx
            typeface = android.graphics.Typeface.DEFAULT_BOLD
            style = android.graphics.Paint.Style.FILL
        }
    }
    var canvasWidthPx by remember { mutableFloatStateOf(0f) }
    var canvasHeightPx by remember { mutableFloatStateOf(0f) }

    val scrollDuration = 7.0f / settings.speedFactor.coerceAtLeast(0.1f)
    val fixedDuration = 4.0f
    val maxTracks = if (canvasHeightPx > 0f) ((canvasHeightPx * settings.areaFraction) / lineHeightPx).toInt().coerceAtLeast(1) else 8
    val halfTracks = (maxTracks / 2).coerceAtLeast(1)

    var layoutData by remember { mutableStateOf(Triple(IntArray(0), FloatArray(0), FloatArray(0))) }

    LaunchedEffect(comments, fontPx, scrollDuration, maxTracks, settings.preventOverlap, canvasWidthPx) {
        if (comments.isEmpty() || canvasWidthPx <= 0f) {
            layoutData = Triple(IntArray(0), FloatArray(0), FloatArray(0))
            return@LaunchedEffect
        }
        val computed = withContext(Dispatchers.Default) {
            val measurePaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                textSize = fontPx
                typeface = android.graphics.Typeface.DEFAULT_BOLD
            }
            val tracks = IntArray(comments.size) { -1 }
            val widths = FloatArray(comments.size)
            val spawnTimes = FloatArray(comments.size) { comments[it].timeSec }
            val trackTailClearT = FloatArray(maxTracks) { Float.NEGATIVE_INFINITY }
            val trackExitT = FloatArray(maxTracks) { Float.NEGATIVE_INFINITY }
            val topFreeAt = FloatArray(halfTracks) { Float.NEGATIVE_INFINITY }
            val bottomFreeAt = FloatArray(halfTracks) { Float.NEGATIVE_INFINITY }

            for (i in comments.indices) {
                val c = comments[i]
                val tw = measurePaint.measureText(c.text)
                widths[i] = tw
                when (c.mode) {
                    5 -> {
                        var chosen = -1
                        if (settings.preventOverlap) {
                            for (t in 0 until halfTracks) {
                                if (c.timeSec >= topFreeAt[t]) { chosen = t; break }
                            }
                        } else {
                            chosen = i % halfTracks
                        }
                        if (chosen >= 0) {
                            topFreeAt[chosen] = c.timeSec + fixedDuration
                            tracks[i] = chosen
                        }
                    }
                    4 -> {
                        var chosen = -1
                        if (settings.preventOverlap) {
                            for (t in 0 until halfTracks) {
                                if (c.timeSec >= bottomFreeAt[t]) { chosen = t; break }
                            }
                        } else {
                            chosen = i % halfTracks
                        }
                        if (chosen >= 0) {
                            bottomFreeAt[chosen] = c.timeSec + fixedDuration
                            tracks[i] = chosen
                        }
                    }
                    else -> {
                        val v = (canvasWidthPx + tw + 32f) / scrollDuration
                        var chosen = -1
                        var startT = c.timeSec
                        if (settings.preventOverlap) {
                            for (t in 0 until maxTracks) {
                                if (c.timeSec >= trackTailClearT[t] && (c.timeSec + scrollDuration) >= trackExitT[t]) {
                                    chosen = t
                                    break
                                }
                            }
                            if (chosen < 0) {
                                var bestT = -1
                                var earliestT = Float.POSITIVE_INFINITY
                                for (t in 0 until maxTracks) {
                                    val needed = maxOf(trackTailClearT[t], trackExitT[t] - scrollDuration)
                                    if (needed < earliestT) {
                                        earliestT = needed
                                        bestT = t
                                    }
                                }
                                if (bestT >= 0 && earliestT - c.timeSec <= 3.5f) {
                                    chosen = bestT
                                    startT = earliestT
                                }
                            }
                        } else {
                            chosen = i % maxTracks
                        }
                        if (chosen >= 0) {
                            trackTailClearT[chosen] = startT + (tw + 24f) / v
                            trackExitT[chosen] = startT + scrollDuration
                            tracks[i] = chosen
                            spawnTimes[i] = startT
                        }
                    }
                }
            }
            Triple(tracks, widths, spawnTimes)
        }
        layoutData = computed
    }

    val textBitmapCache = remember(comments, fontPx) { android.util.LruCache<Int, Bitmap>(128) }
    val fontMetrics = remember(fontPx) { fillPaintForMetrics.fontMetrics }
    val strokeW = (fontPx * 0.11f).coerceIn(2.2f, 4.2f)
    val padPx = (strokeW + 2f).toInt().coerceAtLeast(3)
    val bmpHeightPx = (fontMetrics.descent - fontMetrics.ascent + padPx * 2f).toInt().coerceAtLeast(8)
    val textBaseY = padPx - fontMetrics.ascent
    DisposableEffect(comments, fontPx) {
        onDispose { textBitmapCache.evictAll() }
    }

    val renderView = remember {
        TvDanmakuRenderView(context).apply {
            onSizeUpdated = { w, h ->
                canvasWidthPx = w
                canvasHeightPx = h
            }
        }
    }

    LaunchedEffect(comments, layoutData, fontPx, isPlaying, settings.offsetSec) {
        val assignedTracks = layoutData.first
        val widths = layoutData.second
        if (comments.isEmpty() || assignedTracks.size != comments.size) return@LaunchedEffect
        withContext(Dispatchers.Default) {
            val bgFill = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                textSize = fontPx
                typeface = android.graphics.Typeface.DEFAULT_BOLD
                style = android.graphics.Paint.Style.FILL
            }
            val bgStroke = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                textSize = fontPx
                typeface = android.graphics.Typeface.DEFAULT_BOLD
                style = android.graphics.Paint.Style.STROKE
                strokeWidth = strokeW
                strokeJoin = android.graphics.Paint.Join.ROUND
                color = 0xD2000000.toInt()
            }
            while (true) {
                val curSec = (renderView.smoothPosMsD / 1000.0).toFloat() + settings.offsetSec
                val winStart = curSec - 0.5f
                val winEnd = curSec + 2.8f
                var l = 0
                var r = comments.size
                while (l < r) {
                    val m = (l + r) ushr 1
                    if (comments[m].timeSec < winStart) l = m + 1 else r = m
                }
                var rendered = 0
                var i = l
                while (i < comments.size && comments[i].timeSec <= winEnd && rendered < 24) {
                    if (assignedTracks[i] >= 0 && textBitmapCache.get(i) == null) {
                        val tw = widths[i]
                        if (tw > 0f && tw < 2000f) {
                            val c = comments[i]
                            val bw = (tw + padPx * 2f).toInt().coerceIn(8, 2048)
                            val bmp = runCatching {
                                Bitmap.createBitmap(bw, bmpHeightPx, Bitmap.Config.ARGB_8888).also { b ->
                                    val cnv = android.graphics.Canvas(b)
                                    bgFill.color = (c.colorInt and 0x00FFFFFF) or (0xFF shl 24)
                                    cnv.drawText(c.text, padPx.toFloat(), textBaseY, bgStroke)
                                    cnv.drawText(c.text, padPx.toFloat(), textBaseY, bgFill)
                                }
                            }.getOrNull()
                            if (bmp != null) {
                                textBitmapCache.put(i, bmp)
                                rendered++
                            }
                        }
                    }
                    i++
                }
                kotlinx.coroutines.delay(if (rendered >= 24) 60L else 220L)
            }
        }
    }

    androidx.compose.ui.viewinterop.AndroidView(
        factory = { renderView },
        update = { view ->
            view.updateComments(comments)
            view.assignedTracks = layoutData.first
            view.widths = layoutData.second
            view.spawnTimes = layoutData.third
            view.settings = settings
            view.positionProvider = { latestPosProvider() }
            view.isPlaying = isPlaying
            view.playbackSpeed = playbackSpeed
            view.fontPx = fontPx
            view.lineHeightPx = lineHeightPx
            view.scrollDuration = scrollDuration
            view.fixedDuration = fixedDuration
            view.maxTracks = maxTracks
            view.padPx = padPx
            view.bmpHeightPx = bmpHeightPx
            view.textBaseY = textBaseY
            view.textBitmapCache = textBitmapCache
            view.updateLoopState()
        },
        modifier = modifier.clipToBounds()
    )
}

@Composable
private fun TvBoxVodMetaCard(detail: VodDetail) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = TvSurfaceDark,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            TvSingleLineText(detail.item.vodName, fontWeight = FontWeight.Bold, fontSize = 17.5.sp, color = TvTextPrimary)
            val meta = listOf(detail.item.typeName, detail.item.vodYear, detail.item.vodArea, detail.item.vodRemarks)
                .filter { it.isNotBlank() }
                .joinToString(" · ")
            if (meta.isNotBlank()) {
                TvSingleLineText(meta, fontSize = 13.sp, color = TvFocusBorderColor, fontWeight = FontWeight.Medium)
            }
            if (detail.item.vodDirector.isNotBlank()) {
                TvSingleLineText("导演：${detail.item.vodDirector}", fontSize = 12.5.sp, color = TvTextSecondary)
            }
            if (detail.item.vodActor.isNotBlank()) {
                Text("主演：${detail.item.vodActor}", fontSize = 12.5.sp, lineHeight = 16.sp, color = TvTextSecondary, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            if (detail.item.vodContent.isNotBlank()) {
                Text(detail.item.vodContent, fontSize = 12.5.sp, lineHeight = 16.5.sp, color = TvTextSecondary, maxLines = 4, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun TvBoxEpisodeSelectorPane(
    detail: VodDetail,
    currentLineIndex: Int,
    currentEpisodeIndex: Int,
    currentEpisodeFocusRequester: FocusRequester? = null,
    onSelectLine: (Int) -> Unit,
    onSelectEpisode: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
        modifier = modifier
    ) {
        Column(modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            val episodes = detail.playLines.getOrNull(currentLineIndex)?.episodes.orEmpty()
            if (detail.item.siteKey != "__local__" && detail.item.siteKey != "__openlist__") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    TvSingleLineText("播放线路", fontWeight = FontWeight.SemiBold, fontSize = 14.5.sp, color = TvTextSecondary)
                    LazyRow(
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 2.dp, vertical = 2.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        itemsIndexed(detail.playLines) { idx, line ->
                            TvActionButton(
                                text = line.flag,
                                selected = idx == currentLineIndex,
                                accent = idx == currentLineIndex,
                                fontSize = 14.sp,
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 5.dp),
                                onClick = { onSelectLine(idx) }
                            )
                        }
                    }
                    TvSingleLineText("选集（共 ${episodes.size} 集）", fontWeight = FontWeight.SemiBold, fontSize = 14.5.sp, color = TvFocusBorderColor)
                }
            } else {
                TvSingleLineText("选集（共 ${episodes.size} 集）", fontWeight = FontWeight.SemiBold, fontSize = 15.sp, color = TvFocusBorderColor)
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
            ) {
                TvBoxCollapsibleEpisodeGrid(
                    episodes = episodes,
                    currentEpisodeIndex = currentEpisodeIndex,
                    darkOverlay = false,
                    currentEpisodeFocusRequester = currentEpisodeFocusRequester,
                    onSelectEpisode = onSelectEpisode
                )
            }
        }
    }
}

@Composable
private fun TvBoxCollapsibleEpisodeGrid(
    episodes: List<VodEpisode>,
    currentEpisodeIndex: Int,
    darkOverlay: Boolean,
    autoFocusCurrent: Boolean = false,
    currentEpisodeFocusRequester: FocusRequester? = null,
    onSelectEpisode: (Int) -> Unit
) {
    val groupSize = 50
    val activeGroup = (currentEpisodeIndex.coerceAtLeast(0)) / groupSize
    var expandedGroups by remember(episodes.size, currentEpisodeIndex) {
        mutableStateOf(setOf(activeGroup))
    }

    if (episodes.size <= groupSize) {
        TvBoxEpisodeRows(
            indexedEpisodes = episodes.withIndex().toList(),
            currentEpisodeIndex = currentEpisodeIndex,
            darkOverlay = darkOverlay,
            autoFocusCurrent = autoFocusCurrent,
            currentEpisodeFocusRequester = currentEpisodeFocusRequester,
            onSelectEpisode = onSelectEpisode
        )
        return
    }

    val totalGroups = (episodes.size + groupSize - 1) / groupSize
    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        for (g in 0 until totalGroups) {
            val start = g * groupSize
            val end = minOf(start + groupSize, episodes.size)
            val isExpanded = expandedGroups.contains(g)
            val hasActive = currentEpisodeIndex in start until end
            Surface(
                onClick = {
                    expandedGroups = if (isExpanded) expandedGroups - g else expandedGroups + g
                },
                shape = RoundedCornerShape(10.dp),
                color = when {
                    darkOverlay && hasActive -> Color(0xFF0369A1)
                    darkOverlay -> Color(0xFF1E293B).copy(alpha = 0.86f)
                    hasActive -> TvSurfaceSelected.copy(alpha = if (TvIsDarkTheme) 0.26f else 0.18f)
                    else -> TvSurfaceDark
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 9.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "第 ${start + 1} - $end 集",
                        fontSize = 12.5.sp,
                        fontWeight = if (hasActive) FontWeight.Bold else FontWeight.SemiBold,
                        color = if (darkOverlay) Color.White else TvTextPrimary
                    )
                    Text(
                        text = if (isExpanded) "收起 ▲" else "展开 ▼",
                        fontSize = 11.5.sp,
                        color = if (darkOverlay) Color.White.copy(alpha = 0.86f) else TvTextSecondary
                    )
                }
            }
            if (isExpanded) {
                TvBoxEpisodeRows(
                    indexedEpisodes = episodes.withIndex().toList().subList(start.coerceIn(0, episodes.size), end.coerceIn(start.coerceIn(0, episodes.size), episodes.size)),
                    currentEpisodeIndex = currentEpisodeIndex,
                    darkOverlay = darkOverlay,
                    autoFocusCurrent = autoFocusCurrent,
                    currentEpisodeFocusRequester = currentEpisodeFocusRequester,
                    onSelectEpisode = onSelectEpisode
                )
            }
        }
    }
}

@Composable
private fun TvBoxEpisodeRows(
    indexedEpisodes: List<IndexedValue<VodEpisode>>,
    currentEpisodeIndex: Int,
    darkOverlay: Boolean,
    autoFocusCurrent: Boolean = false,
    currentEpisodeFocusRequester: FocusRequester? = null,
    onSelectEpisode: (Int) -> Unit
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        val cols = if (darkOverlay) 3 else 5
        val chunked = indexedEpisodes.chunked(cols)
        chunked.forEach { rowEps ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                rowEps.forEach { (eIdx, ep) ->
                    val selected = eIdx == currentEpisodeIndex
                    val epFocusReq = if (selected) {
                        currentEpisodeFocusRequester ?: if (autoFocusCurrent) remember { FocusRequester() } else null
                    } else null
                    if (autoFocusCurrent && selected && epFocusReq != null) {
                        LaunchedEffect(Unit) {
                            kotlinx.coroutines.delay(60L)
                            runCatching { epFocusReq.requestFocus() }
                        }
                    }
                    TvActionButton(
                        text = ep.name,
                        selected = selected,
                        accent = selected,
                        fontSize = if (darkOverlay) 14.sp else 15.sp,
                        minFontSize = if (darkOverlay) 11.5.sp else 12.sp,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        focusRequester = epFocusReq,
                        marqueeWhenFocused = true,
                        marqueeWhenSelected = true,
                        onDarkOverlay = darkOverlay,
                        onClick = { onSelectEpisode(eIdx) },
                        modifier = Modifier.weight(1f)
                    )
                }
                repeat(cols - rowEps.size) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@kotlin.OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TvBoxOrganizeDialog(
    state: com.jaben.jtv.data.TvBoxOrganizeState,
    onMinimize: () -> Unit,
    onRestart: () -> Unit,
    onDismiss: () -> Unit
) {
    val actionBtnFocus = remember { FocusRequester() }
    LaunchedEffect(state.isRunning) {
        kotlinx.coroutines.delay(50L)
        runCatching { actionBtnFocus.requestFocus() }
    }
    val total = state.totalSteps.coerceAtLeast(1)
    val done = state.completedSteps.coerceIn(0, total)
    val progress = (done.toFloat() / total.toFloat()).coerceIn(0f, 1f)
    val pct = (progress * 100f).roundToInt()

    val maxOrgHeight = (LocalConfiguration.current.screenHeightDp * 0.88f).dp.coerceAtMost(500.dp)
    Dialog(
        onDismissRequest = { if (state.isRunning) onMinimize() else onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .widthIn(max = 620.dp)
                .heightIn(max = maxOrgHeight)
                .clip(RoundedCornerShape(18.dp))
                .background(TvSurfaceDark)
                .border(1.5.dp, TvFocusBorderColor.copy(alpha = 0.65f), RoundedCornerShape(18.dp))
                .padding(22.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TvSingleLineText(
                    text = if (state.isRunning) "正在整理全部影视源" else "全部影视源整理汇总",
                    color = TvTextPrimary,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Bold
                )
                TvSingleLineText(
                    text = "进度 $done/$total · $pct%",
                    color = TvFocusBorderColor,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }

            LinearProgressIndicator(
                progress = { progress },
                color = TvFocusBorderColor,
                trackColor = TvSurfaceElevated,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(4.dp))
            )

            TvSingleLineText(
                text = state.currentLabel.ifBlank { "准备整理订阅..." },
                color = TvTextSecondary,
                fontSize = 13.5.sp
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(TvSurfaceElevated)
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                TvSingleLineText(
                    text = "内置 ${state.builtinSubCount} · 自建 ${state.customSubCount} · 保留 ${state.collectedSiteCount} 站（已去重 ${state.duplicateSkippedCount}）",
                    color = TvTextPrimary,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Medium
                )
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(TvBgColor.copy(alpha = 0.65f))
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(state.subLogs.size) { idx ->
                    val line = state.subLogs[idx]
                    val lineColor = when {
                        line.startsWith("[失败]") -> Color(0xFFEF4444)
                        line.startsWith("[自建]") -> TvFocusBorderColor
                        line.startsWith("[去重]") -> if (TvIsDarkTheme) Color(0xFFFBBF24) else Color(0xFFD97706)
                        else -> TvTextSecondary
                    }
                    Text(
                        text = line,
                        color = lineColor,
                        fontSize = 12.5.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (state.isRunning) {
                    TvActionButton(
                        text = "最小化",
                        accent = true,
                        focusRequester = actionBtnFocus,
                        fontSize = 15.sp,
                        onClick = onMinimize,
                        modifier = Modifier.fillMaxWidth()
                    )
                } else {
                    TvActionButton(
                        text = "重新整理",
                        fontSize = 15.sp,
                        onClick = onRestart,
                        modifier = Modifier.weight(1f)
                    )
                    TvActionButton(
                        text = "完成",
                        accent = true,
                        focusRequester = actionBtnFocus,
                        fontSize = 15.sp,
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@kotlin.OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TvBoxSettingsDialog(
    downloadManager: BrowserDownloadManager,
    onCloudDriveAuthUpdated: () -> Unit = {},
    organizeState: com.jaben.jtv.data.TvBoxOrganizeState = com.jaben.jtv.data.TvBoxOrganizeState(),
    onOrganizeAll: () -> Unit = {},
    onRefreshSingleSub: suspend (TvBoxSubscription) -> Result<Int> = { Result.success(0) },
    subscriptions: List<TvBoxSubscription>,
    activeSubId: String,
    danmakuSources: List<com.jaben.jtv.data.DanmakuSource>,
    activeDanmakuSourceId: String,
    searchThreads: Int,
    onSearchThreadsChange: (Int) -> Unit,
    downloadThreads: Int,
    onDownloadThreadsChange: (Int) -> Unit,
    showDownloadedInGallery: Boolean = false,
    onShowDownloadedInGalleryChange: (Boolean) -> Unit = {},
    blockAdultContent: Boolean = true,
    onBlockAdultContentChange: (Boolean) -> Unit = {},
    onDismiss: () -> Unit,
    onSelectSub: (TvBoxSubscription) -> Unit,
    onToggleSubEnabled: (String, Boolean) -> Unit = { _, _ -> },
    onAddSub: (String, String) -> Unit,
    onEditSub: (String, String, String) -> Unit,
    onDeleteSub: (String) -> Unit,
    onSelectDanmaku: (String) -> Unit,
    onAddDanmaku: (String, String) -> Unit,
    onEditDanmaku: (String, String, String) -> Unit,
    onDeleteDanmaku: (String) -> Unit,
    onReorderSubs: (List<String>) -> Unit,
    onReorderDanmaku: (List<String>) -> Unit
) {
    var tab by remember { mutableIntStateOf(0) }
    var showEditorDialog by remember { mutableStateOf(false) }
    var editingId by remember { mutableStateOf<String?>(null) }
    var draftName by remember { mutableStateOf("") }
    var draftUrl by remember { mutableStateOf("") }
    var showCloudDriveLoginDialog by remember { mutableStateOf(false) }
    val ctx = LocalContext.current
    var cloudLoggedCount by remember { mutableIntStateOf(com.jaben.jtv.data.TvBoxCloudDriveAuthManager.loggedInCount(ctx)) }
    val bdm = downloadManager
    var maxConcurrentDownloads by remember { mutableIntStateOf(bdm.getMaxConcurrentDownloads()) }

    val initialTabFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        kotlinx.coroutines.delay(60L)
        runCatching { initialTabFocus.requestFocus() }
    }

    val maxCfgHeight = (LocalConfiguration.current.screenHeightDp * 0.88f).dp.coerceAtMost(540.dp)
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = TvSurfaceDark,
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .widthIn(max = 760.dp)
                .fillMaxHeight(0.88f)
                .heightIn(max = maxCfgHeight)
                .border(1.5.dp, TvFocusBorderColor.copy(alpha = 0.65f), RoundedCornerShape(18.dp))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                val cfgLanUrl by LanPushServer.serverUrl.collectAsState()
                var cfgQrBmp by remember(cfgLanUrl) { mutableStateOf<Bitmap?>(null) }
                LaunchedEffect(cfgLanUrl) {
                    if (cfgLanUrl.isNotBlank()) {
                        cfgQrBmp = withContext(Dispatchers.Default) {
                            QrCodeHelper.generateStyledQrBitmap(
                                content = cfgLanUrl,
                                sizePx = 180,
                                fgColor = android.graphics.Color.BLACK,
                                bgColor = android.graphics.Color.WHITE
                            )
                        }
                    }
                }

                // 顶部标题栏 + 手机扫码推送 + 关闭按钮
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        TvSingleLineText(
                            text = "影视源与弹幕源管理",
                            color = TvTextPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp
                        )
                        if (cfgLanUrl.isNotBlank()) {
                            TvSingleLineText(
                                text = "手机扫码推送：$cfgLanUrl",
                                color = TvFocusBorderColor,
                                fontSize = 11.5.sp
                            )
                        }
                    }
                    if (cfgLanUrl.isNotBlank()) {
                        cfgQrBmp?.let { bmp ->
                            Image(
                                bitmap = bmp.asImageBitmap(),
                                contentDescription = "扫码推送影视源接口",
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(Color.White)
                                    .padding(2.dp)
                            )
                        }
                    }
                    TvActionButton(
                        text = "关闭",
                        icon = Icons.Rounded.Close,
                        onClick = onDismiss,
                        fontSize = 13.sp,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                    )
                }

                // 电视遥控器可左右切换的 Tab 栏
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TvActionButton(
                        text = "影视源 (${subscriptions.size})",
                        selected = tab == 0,
                        onClick = { tab = 0 },
                        fontSize = 13.5.sp,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 7.dp),
                        focusRequester = initialTabFocus,
                        modifier = Modifier.weight(1f)
                    )
                    TvActionButton(
                        text = "弹幕源 (${danmakuSources.size})",
                        selected = tab == 1,
                        onClick = { tab = 1 },
                        fontSize = 13.5.sp,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 7.dp),
                        modifier = Modifier.weight(1f)
                    )
                    TvActionButton(
                        text = "通用设置",
                        selected = tab == 2,
                        onClick = { tab = 2 },
                        fontSize = 13.5.sp,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 7.dp),
                        modifier = Modifier.weight(1f)
                    )
                }

                if (tab == 2) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .verticalScroll(rememberScrollState())
                            .padding(vertical = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        TvFocusCard(
                            onClick = { showCloudDriveLoginDialog = true },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) { isFocused ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f).padding(end = 8.dp),
                                    verticalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    TvSingleLineText(
                                        text = "网盘扫码登录",
                                        color = TvTextPrimary,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 15.sp
                                    )
                                    TvSingleLineText(
                                        text = "已登录 $cloudLoggedCount/4 个网盘（阿里 · 夸克 · UC · 百度）",
                                        fontSize = 12.5.sp,
                                        color = if (isFocused) TvFocusBorderColor else TvTextSecondary
                                    )
                                }
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                    contentDescription = null,
                                    tint = if (isFocused) TvFocusBorderColor else TvTextSecondary
                                )
                            }
                        }
                        TvDanmakuSliderRow(
                            label = "多线程并发搜索（默认 16）",
                            valueText = "$searchThreads 线程",
                            value = searchThreads.toFloat(),
                            valueRange = 1f..64f,
                            step = 2f,
                            onValueChange = { onSearchThreadsChange(it.roundToInt().coerceIn(1, 64)) }
                        )
                        TvDanmakuSliderRow(
                            label = "下载并发线程（默认 4）",
                            valueText = "$downloadThreads 线程",
                            value = downloadThreads.toFloat(),
                            valueRange = 1f..16f,
                            step = 1f,
                            onValueChange = { onDownloadThreadsChange(it.roundToInt().coerceIn(1, 16)) }
                        )
                        TvDanmakuSliderRow(
                            label = "同时最大下载数（默认 3）",
                            valueText = "$maxConcurrentDownloads 个",
                            value = maxConcurrentDownloads.toFloat(),
                            valueRange = 1f..8f,
                            step = 1f,
                            onValueChange = {
                                val v = it.roundToInt().coerceIn(1, 8)
                                maxConcurrentDownloads = v
                                bdm.setMaxConcurrentDownloads(v)
                            }
                        )
                        TvActionButton(
                            text = if (showDownloadedInGallery) "相册显示已下载视频：开启" else "相册显示已下载视频：关闭",
                            selected = showDownloadedInGallery,
                            onClick = { onShowDownloadedInGalleryChange(!showDownloadedInGallery) },
                            fontSize = 14.sp,
                            modifier = Modifier.fillMaxWidth()
                        )
                        TvActionButton(
                            text = if (blockAdultContent) "屏蔽成人内容：开启" else "屏蔽成人内容：关闭",
                            selected = blockAdultContent,
                            accent = blockAdultContent,
                            onClick = { onBlockAdultContentChange(!blockAdultContent) },
                            fontSize = 14.sp,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                } else if (tab == 0) {
                    val subListState = rememberLazyListState()
                    var orderedSubs by remember(subscriptions) { mutableStateOf(subscriptions) }
                    val subScope = rememberCoroutineScope()
                    val subRefreshStatus = remember { mutableStateMapOf<String, String>() }
                    val subRefreshingSet = remember { mutableStateMapOf<String, Boolean>() }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TvSingleLineText(
                            text = if (organizeState.isRunning) {
                                "整理中 ${organizeState.completedSteps}/${organizeState.totalSteps} · 已保留 ${organizeState.collectedSiteCount} 站"
                            } else {
                                "上下选择，左右操作按钮，OK 切换/确认，返回键关闭"
                            },
                            fontSize = 12.sp,
                            color = if (organizeState.isRunning) TvFocusBorderColor else TvTextSecondary,
                            modifier = Modifier.weight(1f).padding(end = 8.dp)
                        )
                        TvActionButton(
                            text = if (organizeState.isRunning) "更新中..." else "全部更新",
                            icon = Icons.Rounded.Sync,
                            enabled = !organizeState.isRunning,
                            onClick = { onOrganizeAll() },
                            fontSize = 12.5.sp,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }

                    LazyColumn(
                        state = subListState,
                        contentPadding = PaddingValues(vertical = 4.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(orderedSubs.size, key = { orderedSubs[it].id }) { idx ->
                            val sub = orderedSubs[idx]
                            val selected = sub.id == activeSubId
                            val isSubUpdating = subRefreshingSet[sub.id] == true
                            val subStatusMsg = subRefreshStatus[sub.id]
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                TvFocusCard(
                                    onClick = { onSelectSub(sub) },
                                    selected = selected,
                                    focusScale = 1.02f,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.weight(1f)
                                ) { isFocused ->
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 8.dp),
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            TvSingleLineText(
                                                text = sub.name,
                                                color = when {
                                                    !sub.enabled -> TvTextSecondary.copy(alpha = 0.65f)
                                                    isFocused || selected -> TvFocusBorderColor
                                                    else -> TvTextPrimary
                                                },
                                                fontWeight = FontWeight.SemiBold,
                                                fontSize = 13.5.sp,
                                                modifier = Modifier.weight(1f, fill = false)
                                            )
                                            if (!sub.enabled) {
                                                Surface(
                                                    shape = RoundedCornerShape(50),
                                                    color = TvTextSecondary.copy(alpha = 0.18f)
                                                ) {
                                                    TvSingleLineText(
                                                        text = "已关",
                                                        color = TvTextSecondary,
                                                        fontSize = 10.5.sp,
                                                        fontWeight = FontWeight.SemiBold,
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                                    )
                                                }
                                            }
                                            if (selected && sub.enabled) {
                                                Surface(
                                                    shape = RoundedCornerShape(50),
                                                    color = TvFocusBorderColor.copy(alpha = 0.2f)
                                                ) {
                                                    TvSingleLineText(
                                                        text = "当前",
                                                        color = TvFocusBorderColor,
                                                        fontSize = 10.5.sp,
                                                        fontWeight = FontWeight.SemiBold,
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                                    )
                                                }
                                            }
                                        }
                                        TvSingleLineText(
                                            text = sub.url,
                                            color = TvTextSecondary,
                                            fontSize = 11.sp
                                        )
                                        if (!subStatusMsg.isNullOrBlank()) {
                                            TvSingleLineText(
                                                text = subStatusMsg,
                                                color = if (subStatusMsg.startsWith("更新失败")) (if (TvIsDarkTheme) Color(0xFFF87171) else Color(0xFFDC2626)) else TvFocusBorderColor,
                                                fontSize = 11.sp
                                            )
                                        }
                                    }
                                }
                                TvActionButton(
                                    text = if (sub.enabled) "开" else "关",
                                    selected = sub.enabled,
                                    accent = sub.enabled,
                                    onClick = { onToggleSubEnabled(sub.id, !sub.enabled) },
                                    fontSize = 12.sp,
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
                                )
                                TvActionButton(
                                    text = if (isSubUpdating) "更新中" else "更新",
                                    enabled = !isSubUpdating && sub.enabled,
                                    onClick = {
                                        if (!isSubUpdating) {
                                            subRefreshingSet[sub.id] = true
                                            subScope.launch {
                                                val res = onRefreshSingleSub(sub)
                                                subRefreshingSet[sub.id] = false
                                                subRefreshStatus[sub.id] = res.fold(
                                                    onSuccess = { cnt -> "已更新 · $cnt 站" },
                                                    onFailure = { err -> "更新失败：${err.message ?: "请检查网络"}" }
                                                )
                                            }
                                        }
                                    },
                                    fontSize = 12.sp,
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
                                )
                                TvActionButton(
                                    text = "上移",
                                    enabled = idx > 0,
                                    onClick = {
                                        if (idx > 0) {
                                            val mutable = orderedSubs.toMutableList()
                                            val moved = mutable.removeAt(idx)
                                            mutable.add(idx - 1, moved)
                                            orderedSubs = mutable
                                            onReorderSubs(mutable.map { it.id })
                                        }
                                    },
                                    fontSize = 12.sp,
                                    contentPadding = PaddingValues(horizontal = 9.dp, vertical = 8.dp)
                                )
                                TvActionButton(
                                    text = "下移",
                                    enabled = idx < orderedSubs.lastIndex,
                                    onClick = {
                                        if (idx < orderedSubs.lastIndex) {
                                            val mutable = orderedSubs.toMutableList()
                                            val moved = mutable.removeAt(idx)
                                            mutable.add(idx + 1, moved)
                                            orderedSubs = mutable
                                            onReorderSubs(mutable.map { it.id })
                                        }
                                    },
                                    fontSize = 12.sp,
                                    contentPadding = PaddingValues(horizontal = 9.dp, vertical = 8.dp)
                                )
                                if (!sub.isPreset) {
                                    TvActionButton(
                                        text = "编辑",
                                        onClick = {
                                            editingId = sub.id
                                            draftName = sub.name
                                            draftUrl = sub.url
                                            showEditorDialog = true
                                        },
                                        fontSize = 12.sp,
                                        contentPadding = PaddingValues(horizontal = 9.dp, vertical = 8.dp)
                                    )
                                    TvActionButton(
                                        text = "删除",
                                        onClick = { onDeleteSub(sub.id) },
                                        fontSize = 12.sp,
                                        contentPadding = PaddingValues(horizontal = 9.dp, vertical = 8.dp)
                                    )
                                }
                            }
                        }
                    }
                } else {
                    val dmListState = rememberLazyListState()
                    var orderedDm by remember(danmakuSources) { mutableStateOf(danmakuSources) }

                    TvSingleLineText(
                        text = "上下选择弹幕源，左右操作上移/下移/编辑/删除，OK 确认",
                        fontSize = 12.sp,
                        color = TvTextSecondary
                    )

                    LazyColumn(
                        state = dmListState,
                        contentPadding = PaddingValues(vertical = 4.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(orderedDm.size, key = { orderedDm[it].id }) { idx ->
                            val src = orderedDm[idx]
                            val selected = src.id == activeDanmakuSourceId
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                TvFocusCard(
                                    onClick = { onSelectDanmaku(src.id) },
                                    selected = selected,
                                    focusScale = 1.02f,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.weight(1f)
                                ) { isFocused ->
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 8.dp),
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                                        ) {
                                            if (src.isBuiltinHidden) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Lock,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(13.dp),
                                                    tint = TvFocusBorderColor
                                                )
                                            }
                                            TvSingleLineText(
                                                text = src.name,
                                                color = if (isFocused || selected) TvFocusBorderColor else TvTextPrimary,
                                                fontWeight = FontWeight.SemiBold,
                                                fontSize = 13.5.sp,
                                                modifier = Modifier.weight(1f, fill = false)
                                            )
                                            if (selected) {
                                                Surface(
                                                    shape = RoundedCornerShape(50),
                                                    color = TvFocusBorderColor.copy(alpha = 0.2f)
                                                ) {
                                                    TvSingleLineText(
                                                        text = "当前",
                                                        color = TvFocusBorderColor,
                                                        fontSize = 10.5.sp,
                                                        fontWeight = FontWeight.SemiBold,
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                                    )
                                                }
                                            }
                                        }
                                        if (!src.isBuiltinHidden) {
                                            TvSingleLineText(
                                                text = src.url,
                                                color = TvTextSecondary,
                                                fontSize = 11.sp
                                            )
                                        }
                                    }
                                }
                                TvActionButton(
                                    text = "上移",
                                    enabled = idx > 0,
                                    onClick = {
                                        if (idx > 0) {
                                            val mutable = orderedDm.toMutableList()
                                            val moved = mutable.removeAt(idx)
                                            mutable.add(idx - 1, moved)
                                            orderedDm = mutable
                                            onReorderDanmaku(mutable.map { it.id })
                                        }
                                    },
                                    fontSize = 12.sp,
                                    contentPadding = PaddingValues(horizontal = 9.dp, vertical = 8.dp)
                                )
                                TvActionButton(
                                    text = "下移",
                                    enabled = idx < orderedDm.lastIndex,
                                    onClick = {
                                        if (idx < orderedDm.lastIndex) {
                                            val mutable = orderedDm.toMutableList()
                                            val moved = mutable.removeAt(idx)
                                            mutable.add(idx + 1, moved)
                                            orderedDm = mutable
                                            onReorderDanmaku(mutable.map { it.id })
                                        }
                                    },
                                    fontSize = 12.sp,
                                    contentPadding = PaddingValues(horizontal = 9.dp, vertical = 8.dp)
                                )
                                if (!src.isBuiltinHidden) {
                                    TvActionButton(
                                        text = "编辑",
                                        onClick = {
                                            editingId = src.id
                                            draftName = src.name
                                            draftUrl = src.url
                                            showEditorDialog = true
                                        },
                                        fontSize = 12.sp,
                                        contentPadding = PaddingValues(horizontal = 9.dp, vertical = 8.dp)
                                    )
                                    TvActionButton(
                                        text = "删除",
                                        onClick = { onDeleteDanmaku(src.id) },
                                        fontSize = 12.sp,
                                        contentPadding = PaddingValues(horizontal = 9.dp, vertical = 8.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // 底部操作按钮栏
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (tab != 2) {
                        TvActionButton(
                            text = if (tab == 0) "添加影视源" else "添加弹幕源",
                            icon = Icons.Rounded.Add,
                            onClick = {
                                editingId = null
                                draftName = ""
                                draftUrl = ""
                                showEditorDialog = true
                            },
                            fontSize = 14.sp,
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 9.dp),
                            modifier = Modifier.weight(1f)
                        )
                    }
                    TvActionButton(
                        text = "完成",
                        accent = true,
                        onClick = onDismiss,
                        fontSize = 14.sp,
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 9.dp),
                        modifier = Modifier.weight(if (tab == 2) 1f else 0.7f)
                    )
                }
            }
        }
    }

    if (showEditorDialog) {
        val isEdit = editingId != null
        val maxEditorHeight = (LocalConfiguration.current.screenHeightDp * 0.88f).dp.coerceAtMost(480.dp)
        Dialog(
            onDismissRequest = { showEditorDialog = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = TvSurfaceDark,
                modifier = Modifier
                    .fillMaxWidth(0.92f)
                    .widthIn(max = 500.dp)
                    .heightIn(max = maxEditorHeight)
                    .border(1.5.dp, TvFocusBorderColor.copy(alpha = 0.65f), RoundedCornerShape(16.dp))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    TvSingleLineText(
                        text = if (tab == 0) (if (isEdit) "编辑影视源" else "添加影视源") else (if (isEdit) "编辑弹幕源" else "添加弹幕源"),
                        color = TvTextPrimary,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold
                    )
                    TvConfirmImeOutlinedTextField(
                        value = draftName,
                        onValueChange = { draftName = it },
                        label = { Text(if (tab == 0) "影视源名称（可选）" else "弹幕源名称（可选）", fontSize = 12.sp) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    TvConfirmImeOutlinedTextField(
                        value = draftUrl,
                        onValueChange = { draftUrl = it },
                        label = { Text(if (tab == 0) "TVBox 配置接口 URL" else "LogVar 弹幕接口 URL", fontSize = 12.sp) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        TvActionButton(
                            text = "取消",
                            onClick = { showEditorDialog = false },
                            fontSize = 13.5.sp,
                            modifier = Modifier.weight(1f)
                        )
                        TvActionButton(
                            text = if (isEdit) "保存" else "添加",
                            accent = true,
                            enabled = draftUrl.isNotBlank(),
                            onClick = {
                                if (draftUrl.isNotBlank()) {
                                    val eid = editingId
                                    if (tab == 0) {
                                        if (eid != null) onEditSub(eid, draftName, draftUrl) else onAddSub(draftName, draftUrl)
                                    } else {
                                        if (eid != null) onEditDanmaku(eid, draftName, draftUrl) else onAddDanmaku(draftName, draftUrl)
                                    }
                                    showEditorDialog = false
                                }
                            },
                            fontSize = 13.5.sp,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }

    if (showCloudDriveLoginDialog) {
        TvBoxCloudDriveLoginDialog(
            onDismiss = {
                cloudLoggedCount = com.jaben.jtv.data.TvBoxCloudDriveAuthManager.loggedInCount(ctx)
                showCloudDriveLoginDialog = false
            },
            onCredentialChanged = {
                cloudLoggedCount = com.jaben.jtv.data.TvBoxCloudDriveAuthManager.loggedInCount(ctx)
                onCloudDriveAuthUpdated()
            }
        )
    }
}

@Composable
private fun TvBoxCloudDriveLoginDialog(
    onDismiss: () -> Unit,
    onCredentialChanged: () -> Unit
) {
    val context = LocalContext.current
    var selectedDrive by remember { mutableStateOf(com.jaben.jtv.data.CloudDriveType.ALI) }
    var session by remember { mutableStateOf<com.jaben.jtv.data.CloudDriveQrSession?>(null) }
    var qrBitmap by remember { mutableStateOf<android.graphics.Bitmap?>(null) }
    var statusText by remember { mutableStateOf("正在获取登录二维码...") }
    var isLoadingQr by remember { mutableStateOf(false) }
    var refreshTrigger by remember { mutableIntStateOf(0) }
    var isLoggedIn by remember { mutableStateOf(com.jaben.jtv.data.TvBoxCloudDriveAuthManager.isLoggedIn(context, selectedDrive)) }
    var showManualInput by remember { mutableStateOf(false) }
    var manualDraft by remember { mutableStateOf("") }

    LaunchedEffect(selectedDrive, refreshTrigger) {
        isLoggedIn = com.jaben.jtv.data.TvBoxCloudDriveAuthManager.isLoggedIn(context, selectedDrive)
        manualDraft = com.jaben.jtv.data.TvBoxCloudDriveAuthManager.getCredential(context, selectedDrive)
        isLoadingQr = true
        qrBitmap = null
        session = null
        statusText = "正在获取${selectedDrive.displayName}二维码..."
        val res = com.jaben.jtv.data.TvBoxCloudDriveAuthManager.generateQrSession(selectedDrive)
        isLoadingQr = false
        if (res.isSuccess) {
            val s = res.getOrThrow()
            session = s
            qrBitmap = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
                runCatching {
                    com.jaben.jtv.tools.qr.QrCodeHelper.generateStyledQrBitmap(content = s.qrContent, sizePx = 420)
                }.getOrNull()
            }
            statusText = selectedDrive.appHint
        } else {
            statusText = "获取二维码失败：${res.exceptionOrNull()?.message ?: "请检查网络"}"
        }
    }

    LaunchedEffect(session) {
        val activeSession = session ?: return@LaunchedEffect
        while (true) {
            kotlinx.coroutines.delay(2000L)
            when (val poll = com.jaben.jtv.data.TvBoxCloudDriveAuthManager.pollQrStatus(activeSession)) {
                is com.jaben.jtv.data.CloudDrivePollResult.Waiting -> Unit
                is com.jaben.jtv.data.CloudDrivePollResult.Scanned -> {
                    statusText = "已扫码，请在手机上点击确认登录"
                }
                is com.jaben.jtv.data.CloudDrivePollResult.Expired -> {
                    statusText = "二维码已过期，请点击下方「刷新二维码」"
                    break
                }
                is com.jaben.jtv.data.CloudDrivePollResult.Success -> {
                    com.jaben.jtv.data.TvBoxCloudDriveAuthManager.saveCredential(context, activeSession.drive, poll.credential)
                    isLoggedIn = true
                    manualDraft = poll.credential
                    statusText = "${activeSession.drive.displayName}登录成功！已自动保存凭证"
                    onCredentialChanged()
                    Toast.makeText(context, "${activeSession.drive.displayName}登录成功", Toast.LENGTH_SHORT).show()
                    break
                }
                is com.jaben.jtv.data.CloudDrivePollResult.Error -> {
                    statusText = poll.message
                }
            }
        }
    }

    val closeCloudFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        kotlinx.coroutines.delay(60L)
        runCatching { closeCloudFocus.requestFocus() }
    }
    val maxCloudHeight = (LocalConfiguration.current.screenHeightDp * 0.88f).dp.coerceAtMost(540.dp)
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = TvSurfaceDark,
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .widthIn(max = 540.dp)
                .heightIn(max = maxCloudHeight)
                .border(1.5.dp, TvFocusBorderColor.copy(alpha = 0.65f), RoundedCornerShape(18.dp))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TvSingleLineText("网盘扫码登录", color = TvTextPrimary, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                    if (isLoggedIn) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = Color(0xFF22C55E).copy(alpha = 0.20f)
                        ) {
                            TvSingleLineText(
                                text = "已登录",
                                fontSize = 12.sp,
                                color = if (TvIsDarkTheme) Color(0xFF4ADE80) else Color(0xFF15803D),
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    com.jaben.jtv.data.CloudDriveType.entries.forEach { drive ->
                        val active = selectedDrive == drive
                        val logged = com.jaben.jtv.data.TvBoxCloudDriveAuthManager.isLoggedIn(context, drive)
                        TvActionButton(
                            text = if (logged) "✓ ${drive.displayName}" else drive.displayName,
                            selected = active,
                            accent = active,
                            fontSize = 14.sp,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                            onClick = { selectedDrive = drive },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color.White,
                    modifier = Modifier.size(210.dp)
                ) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        if (isLoadingQr) {
                            CircularProgressIndicator(modifier = Modifier.size(32.dp), color = TvFocusBorderColor)
                        } else if (qrBitmap != null) {
                            androidx.compose.foundation.Image(
                                bitmap = qrBitmap!!.asImageBitmap(),
                                contentDescription = selectedDrive.displayName,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(10.dp)
                            )
                        } else {
                            TvSingleLineText("暂无二维码", color = Color.Gray, fontSize = 13.sp)
                        }
                    }
                }
                Text(
                    text = statusText,
                    fontSize = 13.5.sp,
                    color = TvTextSecondary,
                    textAlign = TextAlign.Center
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    TvActionButton(
                        text = "刷新二维码",
                        onClick = { refreshTrigger++ },
                        modifier = Modifier.weight(1f)
                    )
                    if (isLoggedIn) {
                        TvActionButton(
                            text = "清除凭证",
                            onClick = {
                                com.jaben.jtv.data.TvBoxCloudDriveAuthManager.clearCredential(context, selectedDrive)
                                isLoggedIn = false
                                manualDraft = ""
                                onCredentialChanged()
                                Toast.makeText(context, "已清除${selectedDrive.displayName}登录凭证", Toast.LENGTH_SHORT).show()
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    TvActionButton(
                        text = "完成",
                        accent = true,
                        focusRequester = closeCloudFocus,
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
    if (false) AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("网盘扫码登录", fontSize = 17.sp, fontWeight = FontWeight.Bold)
                if (isLoggedIn) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = Color(0xFF22C55E).copy(alpha = 0.16f)
                    ) {
                        Text(
                            text = "已登录",
                            fontSize = 11.sp,
                            color = Color(0xFF16A34A),
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    com.jaben.jtv.data.CloudDriveType.entries.forEach { drive ->
                        val active = selectedDrive == drive
                        val logged = com.jaben.jtv.data.TvBoxCloudDriveAuthManager.isLoggedIn(context, drive)
                        FilterChip(
                            selected = active,
                            onClick = { selectedDrive = drive },
                            label = {
                                Text(
                                    text = if (logged) "✓ ${drive.displayName}" else drive.displayName,
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color.White,
                    shadowElevation = 2.dp,
                    modifier = Modifier.size(210.dp)
                ) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        if (isLoadingQr) {
                            CircularProgressIndicator(modifier = Modifier.size(32.dp))
                        } else if (qrBitmap != null) {
                            androidx.compose.foundation.Image(
                                bitmap = qrBitmap!!.asImageBitmap(),
                                contentDescription = selectedDrive.displayName,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(12.dp)
                            )
                        } else {
                            Text("暂无二维码", color = Color.Gray, fontSize = 13.sp)
                        }
                    }
                }

                Text(
                    text = statusText,
                    fontSize = 12.5.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { refreshTrigger++ },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("刷新二维码", fontSize = 12.5.sp, maxLines = 1, softWrap = false)
                    }
                    if (isLoggedIn) {
                        OutlinedButton(
                            onClick = {
                                com.jaben.jtv.data.TvBoxCloudDriveAuthManager.clearCredential(context, selectedDrive)
                                isLoggedIn = false
                                manualDraft = ""
                                onCredentialChanged()
                                Toast.makeText(context, "已清除${selectedDrive.displayName}登录凭证", Toast.LENGTH_SHORT).show()
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("清除凭证", fontSize = 12.5.sp, color = MaterialTheme.colorScheme.error, maxLines = 1, softWrap = false)
                        }
                    }
                }

                TextButton(onClick = { showManualInput = !showManualInput }) {
                    Text(if (showManualInput) "收起手动输入" else "手动粘贴 Token / Cookie", fontSize = 12.sp)
                }

                if (showManualInput) {
                    TvConfirmImeOutlinedTextField(
                        value = manualDraft,
                        onValueChange = { manualDraft = it },
                        label = { Text("${selectedDrive.displayName} Token / Cookie") },
                        singleLine = false,
                        maxLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = {
                            com.jaben.jtv.data.TvBoxCloudDriveAuthManager.saveCredential(context, selectedDrive, manualDraft)
                            isLoggedIn = manualDraft.isNotBlank()
                            onCredentialChanged()
                            Toast.makeText(context, "已保存${selectedDrive.displayName}凭证", Toast.LENGTH_SHORT).show()
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("保存凭证", maxLines = 1)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("完成") }
        }
    )
}

@Composable
private fun TvConfirmImeOutlinedTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    singleLine: Boolean = true,
    maxLines: Int = if (singleLine) 1 else 3,
    imeAction: androidx.compose.ui.text.input.ImeAction = androidx.compose.ui.text.input.ImeAction.Done,
    onImeAction: (() -> Unit)? = null
) {
    val keyboardController = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current
    val inputModeManager = androidx.compose.ui.platform.LocalInputModeManager.current
    val isTouchMode = inputModeManager.inputMode == androidx.compose.ui.input.InputMode.Touch
    val context = androidx.compose.ui.platform.LocalContext.current
    val view = androidx.compose.ui.platform.LocalView.current
    val scope = rememberCoroutineScope()
    val focusRequester = remember { FocusRequester() }
    val interactionSource = remember { MutableInteractionSource() }
    var imeUnlocked by remember { mutableStateOf(false) }

    val showIme: () -> Unit = {
        imeUnlocked = true
        scope.launch {
            withFrameNanos { }
            runCatching { focusRequester.requestFocus() }
            kotlinx.coroutines.delay(50L)
            keyboardController?.show()
            val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as? android.view.inputmethod.InputMethodManager
            imm?.showSoftInput(view, android.view.inputmethod.InputMethodManager.SHOW_IMPLICIT)
        }
    }

    LaunchedEffect(interactionSource) {
        interactionSource.interactions.collect { interaction ->
            when (interaction) {
                is androidx.compose.foundation.interaction.PressInteraction.Press -> {
                    imeUnlocked = true
                }
                is androidx.compose.foundation.interaction.PressInteraction.Release -> {
                    showIme()
                }
            }
        }
    }

    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = label,
        singleLine = singleLine,
        maxLines = maxLines,
        readOnly = !isTouchMode && !imeUnlocked,
        interactionSource = interactionSource,
        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = imeAction),
        keyboardActions = androidx.compose.foundation.text.KeyboardActions(
            onDone = {
                imeUnlocked = false
                keyboardController?.hide()
                onImeAction?.invoke()
            },
            onSearch = {
                imeUnlocked = false
                keyboardController?.hide()
                onImeAction?.invoke()
            }
        ),
        modifier = modifier
            .focusRequester(focusRequester)
            .onFocusChanged { state ->
                if (!state.isFocused) {
                    imeUnlocked = false
                }
            }
            .onPreviewKeyEvent { ev ->
                if (!imeUnlocked && ev.type == KeyEventType.KeyDown && isDpadConfirmKey(ev.nativeKeyEvent.keyCode)) {
                    showIme()
                    true
                } else {
                    false
                }
            }
    )
}

@Composable
fun TvBoxDanmakuSearchDialog(
    initialKeyword: String,
    danmakuMgr: TvBoxDanmakuManager,
    onDismiss: () -> Unit,
    onEpisodeBound: ((DanmakuAnimeResult, DanmakuEpisodeResult, Int) -> Unit)? = null,
    onPicked: (String, List<DanmakuComment>) -> Unit
) {
    val scope = rememberCoroutineScope()
    var keyword by remember { mutableStateOf(initialKeyword) }
    var animes by remember { mutableStateOf<List<DanmakuAnimeResult>>(emptyList()) }
    var selectedAnime by remember { mutableStateOf<DanmakuAnimeResult?>(null) }
    var episodes by remember { mutableStateOf<List<DanmakuEpisodeResult>>(emptyList()) }
    var isBusy by remember { mutableStateOf(false) }
    var errMsg by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        if (keyword.isNotBlank()) {
            isBusy = true
            animes = runCatching { danmakuMgr.searchAnime(keyword) }.getOrDefault(emptyList())
            isBusy = false
        }
    }

    val maxDmSearchHeight = (LocalConfiguration.current.screenHeightDp * 0.88f).dp.coerceAtMost(520.dp)
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .widthIn(max = 620.dp)
                .heightIn(max = maxDmSearchHeight)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "手动搜索弹幕",
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = onDismiss, modifier = Modifier.size(30.dp)) {
                        Icon(Icons.Rounded.Close, contentDescription = "关闭", modifier = Modifier.size(18.dp))
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    TvConfirmImeOutlinedTextField(
                        value = keyword,
                        onValueChange = { keyword = it },
                        label = { Text("输入剧名（按确认键呼出输入法）", fontSize = 12.sp) },
                        singleLine = true,
                        imeAction = androidx.compose.ui.text.input.ImeAction.Search,
                        onImeAction = {
                            scope.launch {
                                isBusy = true; errMsg = null; selectedAnime = null; episodes = emptyList()
                                val res = runCatching { danmakuMgr.searchAnime(keyword) }
                                if (res.isSuccess) animes = res.getOrThrow() else errMsg = res.exceptionOrNull()?.message
                                isBusy = false
                            }
                        },
                        modifier = Modifier.weight(1f)
                    )
                    FilledTonalButton(onClick = {
                        scope.launch {
                            isBusy = true; errMsg = null; selectedAnime = null; episodes = emptyList()
                            val res = runCatching { danmakuMgr.searchAnime(keyword) }
                            if (res.isSuccess) animes = res.getOrThrow() else errMsg = res.exceptionOrNull()?.message
                            isBusy = false
                        }
                    }) { Text("搜索", maxLines = 1) }
                }

                if (isBusy) {
                    Box(modifier = Modifier.fillMaxWidth().padding(8.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                    }
                }
                errMsg?.let { Text(it, color = MaterialTheme.colorScheme.error, fontSize = 12.sp) }

                if (selectedAnime != null) {
                    TextButton(
                        onClick = { selectedAnime = null; episodes = emptyList() },
                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp)
                    ) {
                        Text("← 返回剧集列表 (${selectedAnime!!.title})", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    LazyColumn(
                        modifier = Modifier.fillMaxWidth().isolatedVerticalBounce().weight(1f, fill = false).heightIn(max = 240.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        itemsIndexed(episodes) { epIdx, ep ->
                            Surface(
                                onClick = {
                                    scope.launch {
                                        isBusy = true
                                        val res = runCatching { danmakuMgr.fetchCommentsByEpisodeId(ep.episodeId) }
                                        isBusy = false
                                        if (res.isSuccess) {
                                            onEpisodeBound?.invoke(selectedAnime!!, ep, epIdx)
                                            onPicked("${selectedAnime!!.title} · ${ep.episodeTitle}", res.getOrThrow())
                                        } else {
                                            errMsg = res.exceptionOrNull()?.message
                                        }
                                    }
                                },
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(ep.episodeTitle, fontSize = 13.sp, modifier = Modifier.padding(10.dp))
                            }
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxWidth().isolatedVerticalBounce().weight(1f, fill = false).heightIn(max = 260.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(animes) { a ->
                            Surface(
                                onClick = {
                                    selectedAnime = a
                                    scope.launch {
                                        isBusy = true
                                        val res = runCatching { danmakuMgr.getEpisodes(a.animeId) }
                                        isBusy = false
                                        if (res.isSuccess) episodes = res.getOrThrow() else errMsg = res.exceptionOrNull()?.message
                                    }
                                },
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Text(a.title, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    if (a.typeDesc.isNotBlank() || a.episodeCount > 0) {
                                        Text("${a.typeDesc} · ${a.episodeCount} 集", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TvDanmakuSliderRow(
    label: String,
    valueText: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    step: Float,
    onValueChange: (Float) -> Unit
) {
    val focusManager = LocalFocusManager.current
    var isFocused by remember { mutableStateOf(false) }
    val span = (valueRange.endInclusive - valueRange.start).coerceAtLeast(0.0001f)
    val fraction = ((value - valueRange.start) / span).coerceIn(0f, 1f)
    val latestOnChange by rememberUpdatedState(onValueChange)

    fun quantizeAndEmit(targetFraction: Float) {
        val clamped = targetFraction.coerceIn(0f, 1f)
        val raw = valueRange.start + clamped * span
        val quantized = if (step > 0f) {
            val steps = kotlin.math.round((raw - valueRange.start) / step)
            (valueRange.start + steps * step).coerceIn(valueRange.start, valueRange.endInclusive)
        } else {
            raw.coerceIn(valueRange.start, valueRange.endInclusive)
        }
        latestOnChange(quantized)
    }

    val cardBg = if (isFocused) {
        TvSurfaceSelected.copy(alpha = if (TvIsDarkTheme) 0.24f else 0.16f)
    } else {
        TvSurfaceElevated
    }
    val cardBorder = if (isFocused) {
        TvFocusBorderColor
    } else {
        TvTextSecondary.copy(alpha = if (TvIsDarkTheme) 0.18f else 0.28f)
    }
    val trackBg = TvTextSecondary.copy(alpha = if (TvIsDarkTheme) 0.24f else 0.26f)
    val activeFill = if (isFocused) TvFocusBorderColor else TvFocusBorderColor.copy(alpha = 0.78f)
    val stepBtnBg = TvSurfaceDark.copy(alpha = if (TvIsDarkTheme) 0.72f else 0.88f)
    val stepBtnBorder = TvTextSecondary.copy(alpha = if (TvIsDarkTheme) 0.26f else 0.34f)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(cardBg)
            .border(
                width = if (isFocused) 2.2.dp else 1.dp,
                color = cardBorder,
                shape = RoundedCornerShape(10.dp)
            )
            .onFocusChanged { isFocused = it.isFocused }
            .onPreviewKeyEvent { ev ->
                if (ev.type == KeyEventType.KeyDown) {
                    when (ev.nativeKeyEvent.keyCode) {
                        android.view.KeyEvent.KEYCODE_DPAD_LEFT -> {
                            onValueChange((value - step).coerceIn(valueRange.start, valueRange.endInclusive))
                            return@onPreviewKeyEvent true
                        }
                        android.view.KeyEvent.KEYCODE_DPAD_RIGHT -> {
                            onValueChange((value + step).coerceIn(valueRange.start, valueRange.endInclusive))
                            return@onPreviewKeyEvent true
                        }
                        android.view.KeyEvent.KEYCODE_DPAD_UP -> {
                            focusManager.moveFocus(androidx.compose.ui.focus.FocusDirection.Up)
                            return@onPreviewKeyEvent true
                        }
                        android.view.KeyEvent.KEYCODE_DPAD_DOWN -> {
                            focusManager.moveFocus(androidx.compose.ui.focus.FocusDirection.Down)
                            return@onPreviewKeyEvent true
                        }
                    }
                }
                false
            }
            .focusable()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            TvSingleLineText(
                text = label,
                color = TvTextPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f).padding(end = 8.dp)
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(stepBtnBg)
                        .border(1.dp, stepBtnBorder, RoundedCornerShape(8.dp))
                        .clickable {
                            onValueChange((value - step).coerceIn(valueRange.start, valueRange.endInclusive))
                        }
                ) {
                    TvSingleLineText(
                        text = "−",
                        color = TvTextPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                TvSingleLineText(
                    text = valueText,
                    color = if (isFocused) TvFocusBorderColor else TvTextPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold
                )
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(stepBtnBg)
                        .border(1.dp, stepBtnBorder, RoundedCornerShape(8.dp))
                        .clickable {
                            onValueChange((value + step).coerceIn(valueRange.start, valueRange.endInclusive))
                        }
                ) {
                    TvSingleLineText(
                        text = "+",
                        color = TvTextPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
        Box(
            contentAlignment = Alignment.CenterStart,
            modifier = Modifier
                .fillMaxWidth()
                .height(24.dp)
                .pointerInput(valueRange, step) {
                    detectTapGestures { offset ->
                        if (size.width > 0) {
                            quantizeAndEmit(offset.x / size.width.toFloat())
                        }
                    }
                }
                .pointerInput(valueRange, step) {
                    detectHorizontalDragGestures { change, _ ->
                        change.consume()
                        if (size.width > 0) {
                            quantizeAndEmit(change.position.x / size.width.toFloat())
                        }
                    }
                }
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(trackBg)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(fraction)
                        .height(8.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(activeFill)
                )
            }
        }
    }
}

@Composable
private fun TvBoxDanmakuStyleDialog(
    settings: DanmakuSettings,
    seriesTitle: String = "",
    detectedIntroSec: Int? = null,
    onChange: (DanmakuSettings) -> Unit,
    onDismiss: () -> Unit
) {
    var draft by remember { mutableStateOf(settings) }
    LaunchedEffect(draft) {
        if (draft != settings) {
            kotlinx.coroutines.delay(140L)
            onChange(draft)
        }
    }
    val flushAndDismiss = {
        if (draft != settings) onChange(draft)
        onDismiss()
    }
    val firstFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        kotlinx.coroutines.delay(40L)
        runCatching { firstFocus.requestFocus() }
    }
    val maxDmSettingsHeight = (LocalConfiguration.current.screenHeightDp * 0.88f).dp.coerceAtMost(520.dp)
    Dialog(
        onDismissRequest = flushAndDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .widthIn(max = 560.dp)
                .heightIn(max = maxDmSettingsHeight)
                .clip(RoundedCornerShape(18.dp))
                .background(TvSurfaceDark)
                .border(1.5.dp, TvFocusBorderColor.copy(alpha = 0.65f), RoundedCornerShape(18.dp))
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    TvSingleLineText("弹幕显示设置", color = TvTextPrimary, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                    TvSingleLineText("上下键切换选项 · 左右键调节数值", color = TvTextSecondary, fontSize = 12.sp)
                }
                TvActionButton(
                    text = "完成",
                    accent = true,
                    fontSize = 14.sp,
                    onClick = flushAndDismiss
                )
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    TvActionButton(
                        text = if (draft.enabled) "弹幕开关：开启" else "弹幕开关：关闭",
                        selected = draft.enabled,
                        fontSize = 14.sp,
                        focusRequester = firstFocus,
                        onClick = { draft = draft.copy(enabled = !draft.enabled) },
                        modifier = Modifier.weight(1f)
                    )
                    TvActionButton(
                        text = if (draft.preventOverlap) "防遮挡：开启" else "防遮挡：关闭",
                        selected = draft.preventOverlap,
                        fontSize = 14.sp,
                        onClick = { draft = draft.copy(preventOverlap = !draft.preventOverlap) },
                        modifier = Modifier.weight(1f)
                    )
                }
                TvSingleLineText(
                    text = "同屏弹幕数量：${if (draft.maxCount <= 0) "自动优化" else "${draft.maxCount} 条"}",
                    color = TvTextPrimary,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(0 to "自动", 15 to "15条", 30 to "30条", 50 to "50条", 80 to "80条").forEach { (cnt, lbl) ->
                        TvActionButton(
                            text = lbl,
                            selected = draft.maxCount == cnt,
                            accent = draft.maxCount == cnt,
                            fontSize = 13.sp,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 7.dp),
                            onClick = { draft = draft.copy(maxCount = cnt) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                TvDanmakuSliderRow(
                    label = "透明度",
                    valueText = "${(draft.opacity * 100).roundToInt()}%",
                    value = draft.opacity,
                    valueRange = 0.2f..1.0f,
                    step = 0.05f,
                    onValueChange = { draft = draft.copy(opacity = it) }
                )
                TvDanmakuSliderRow(
                    label = "字号大小",
                    valueText = "${draft.fontSizeSp.roundToInt()}sp",
                    value = draft.fontSizeSp,
                    valueRange = 12f..24f,
                    step = 1f,
                    onValueChange = { draft = draft.copy(fontSizeSp = it) }
                )
                TvDanmakuSliderRow(
                    label = "显示区域",
                    valueText = "${(draft.areaFraction * 100).roundToInt()}%",
                    value = draft.areaFraction,
                    valueRange = 0.10f..1.0f,
                    step = 0.05f,
                    onValueChange = {
                        val stepped = ((it * 20f).roundToInt() / 20f).coerceIn(0.10f, 1.0f)
                        draft = draft.copy(areaFraction = stepped)
                    }
                )
                TvDanmakuSliderRow(
                    label = "弹幕速度",
                    valueText = String.format(Locale.US, "%.1fx", draft.speedFactor),
                    value = draft.speedFactor,
                    valueRange = 0.1f..2.0f,
                    step = 0.1f,
                    onValueChange = {
                        val stepped = ((it * 10f).roundToInt() / 10f).coerceIn(0.1f, 2.0f)
                        draft = draft.copy(speedFactor = stepped)
                    }
                )
                val offsetInt = draft.offsetSec.roundToInt()
                val offsetLabel = when {
                    offsetInt == 0 -> "0s"
                    kotlin.math.abs(offsetInt) >= 60 -> {
                        val sign = if (offsetInt > 0) "+" else "-"
                        val absSec = kotlin.math.abs(offsetInt)
                        val m = absSec / 60
                        val s = absSec % 60
                        if (s == 0) "${sign}${m}分 (${sign}${absSec}s)" else "${sign}${m}分${s}秒 (${sign}${absSec}s)"
                    }
                    else -> String.format(Locale.US, "%+ds", offsetInt)
                }
                TvDanmakuSliderRow(
                    label = "时间偏移",
                    valueText = offsetLabel,
                    value = draft.offsetSec,
                    valueRange = -210f..210f,
                    step = 1f,
                    onValueChange = { draft = draft.copy(offsetSec = it.roundToInt().toFloat().coerceIn(-210f, 210f)) }
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(-30 to "-30s", -5 to "-5s", 0 to "归零", 5 to "+5s", 30 to "+30s").forEach { (delta, lbl) ->
                        TvActionButton(
                            text = lbl,
                            selected = delta == 0 && offsetInt == 0,
                            accent = delta == 0 && offsetInt == 0,
                            fontSize = 13.sp,
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp),
                            onClick = {
                                val next = if (delta == 0) 0f else (draft.offsetSec + delta).roundToInt().toFloat().coerceIn(-210f, 210f)
                                draft = draft.copy(offsetSec = next)
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                if (seriesTitle.isNotBlank()) {
                    Text(
                        text = "时间偏移仅对《$seriesTitle》所有剧集生效，其他影片默认 0s",
                        color = TvTextSecondary,
                        fontSize = 11.5.sp
                    )
                }
                if (detectedIntroSec != null && detectedIntroSec >= 45) {
                    TvActionButton(
                        text = "识别到弹幕片头约 ${detectedIntroSec}s · 若源已剪片头点此对齐 (+${detectedIntroSec}s)",
                        accent = kotlin.math.abs(offsetInt - detectedIntroSec) <= 2,
                        fontSize = 12.5.sp,
                        onClick = {
                            draft = draft.copy(offsetSec = detectedIntroSec.toFloat().coerceIn(-210f, 210f))
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

private fun formatMs(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val h = totalSec / 3600L
    val m = (totalSec % 3600L) / 60L
    val s = totalSec % 60L
    return if (h > 0L) String.format(Locale.US, "%d:%02d:%02d", h, m, s)
    else String.format(Locale.US, "%02d:%02d", m, s)
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}


@Composable
private fun TvBoxEpisodeDownloadDialog(
    vodName: String,
    site: TvBoxSite?,
    siteKey: String = "",
    siteApi: String = "",
    vodId: String = "",
    episodes: List<VodEpisode>,
    currentEpisodeIndex: Int,
    currentDanmakuComments: List<DanmakuComment> = emptyList(),
    repo: TvBoxRepository,
    danmakuMgr: TvBoxDanmakuManager,
    downloadManager: BrowserDownloadManager,
    downloadThreads: Int = 4,
    showInGallery: Boolean = false,
    onDanmakuSaved: () -> Unit = {},
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val cleanVodKey = remember(vodName) { vodName.replace('/', '_').trim() }
    val dmItemsSnapshot by downloadManager.items.collectAsState()
    val existingEpKeys = remember(dmItemsSnapshot, cleanVodKey) {
        dmItemsSnapshot.filter {
            it.status != DownloadStatus.FAILED &&
                it.status != DownloadStatus.CANCELLED &&
                (it.vodTitle.equals(cleanVodKey, ignoreCase = true) ||
                    it.vodTitle.equals(vodName.trim(), ignoreCase = true) ||
                    it.fileName.startsWith("${cleanVodKey}_", ignoreCase = true))
        }.map {
            val raw = it.episodeTitle.ifBlank { it.fileName.substringBeforeLast('.').substringAfter('_', it.fileName.substringBeforeLast('.')) }
                .trim().lowercase()
            val num = Regex("\\d+").find(raw)?.value?.toIntOrNull()
            if (num != null) "ep_$num" else raw
        }.toSet()
    }
    fun epKeyOf(name: String): String {
        val raw = name.trim().lowercase()
        val num = Regex("\\d+").find(raw)?.value?.toIntOrNull()
        return if (num != null) "ep_$num" else raw
    }
    val uncachedEpIndices = remember(episodes, existingEpKeys) {
        episodes.indices.filter { epKeyOf(episodes[it].name) !in existingEpKeys }
    }
    var selectedIndices by remember {
        mutableStateOf(
            if (currentEpisodeIndex in episodes.indices && epKeyOf(episodes[currentEpisodeIndex].name) !in existingEpKeys) {
                setOf(currentEpisodeIndex)
            } else emptySet()
        )
    }
    var downloadDanmaku by remember { mutableStateOf(true) }
    var isSubmitting by remember { mutableStateOf(false) }

    val maxEpDlHeight = (LocalConfiguration.current.screenHeightDp * 0.88f).dp.coerceAtMost(520.dp)
    Dialog(
        onDismissRequest = { if (!isSubmitting) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .widthIn(max = 660.dp)
                .heightIn(max = maxEpDlHeight)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "选择下载集数",
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = { if (!isSubmitting) onDismiss() }, modifier = Modifier.size(30.dp)) {
                        Icon(Icons.Rounded.Close, contentDescription = "关闭", modifier = Modifier.size(18.dp))
                    }
                }

                Surface(
                    onClick = { downloadDanmaku = !downloadDanmaku },
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(checked = downloadDanmaku, onCheckedChange = { downloadDanmaku = it })
                        Text("同时下载弹幕", fontSize = 13.5.sp, fontWeight = FontWeight.Medium)
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "已选 ${selectedIndices.size} / ${episodes.size} 集",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    TextButton(
                        enabled = uncachedEpIndices.isNotEmpty(),
                        onClick = {
                            selectedIndices = if (selectedIndices.size >= uncachedEpIndices.size) {
                                emptySet()
                            } else {
                                uncachedEpIndices.toSet()
                            }
                        }
                    ) {
                        Text(
                            when {
                                uncachedEpIndices.isEmpty() -> "已全部缓存"
                                selectedIndices.size >= uncachedEpIndices.size -> "取消全选"
                                else -> "全选"
                            },
                            fontSize = 12.5.sp
                        )
                    }
                }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .isolatedVerticalBounce()
                        .heightIn(max = 260.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(episodes.size) { idx ->
                        val ep = episodes[idx]
                        val isCached = epKeyOf(ep.name) in existingEpKeys
                        val checked = !isCached && selectedIndices.contains(idx)
                        Surface(
                            onClick = {
                                if (isCached) {
                                    android.widget.Toast.makeText(context, "「${ep.name}」已存在下载记录", android.widget.Toast.LENGTH_SHORT).show()
                                } else {
                                    selectedIndices = if (checked) selectedIndices - idx else selectedIndices + idx
                                }
                            },
                            shape = RoundedCornerShape(10.dp),
                            color = when {
                                isCached -> MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.55f)
                                checked -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                                else -> MaterialTheme.colorScheme.surfaceContainerLow
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = checked,
                                    enabled = !isCached,
                                    onCheckedChange = {
                                        if (!isCached) {
                                            selectedIndices = if (checked) selectedIndices - idx else selectedIndices + idx
                                        }
                                    }
                                )
                                Text(
                                    text = ep.name,
                                    fontSize = 13.5.sp,
                                    color = if (isCached) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                if (isCached) {
                                    Text(
                                        text = "已存在",
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = onDismiss, enabled = !isSubmitting) {
                        Text("取消")
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        enabled = selectedIndices.isNotEmpty() && !isSubmitting,
                        onClick = {
                            isSubmitting = true
                            val targets = selectedIndices.sorted()
                            val dmTasks = mutableListOf<Triple<Int, String, String>>()
                            var enqueued = 0
                            for (idx in targets) {
                                val ep = episodes.getOrNull(idx) ?: continue
                                val rawUrl = ep.url.trim()
                                val resolved = if (!rawUrl.startsWith("http://") && !rawUrl.startsWith("https://") && !site?.playUrl.isNullOrBlank()) {
                                    "${site!!.playUrl}$rawUrl"
                                } else rawUrl
                                if (resolved.startsWith("http://") || resolved.startsWith("https://")) {
                                    val cleanVod = vodName.replace(Regex("[\\/:*?\"<>|]"), "_").trim()
                                    val cleanEp = ep.name.replace(Regex("[\\/:*?\"<>|]"), "_").trim()
                                    val ext = when {
                                        resolved.contains(".mkv", ignoreCase = true) -> "mkv"
                                        resolved.contains(".ts", ignoreCase = true) && !resolved.contains(".m3u8", ignoreCase = true) -> "ts"
                                        else -> "mp4"
                                    }
                                    val fileName = "${cleanVod}_${cleanEp}.$ext"
                                    downloadManager.startDownload(
                                        url = resolved,
                                        userAgent = "Mozilla/5.0",
                                        contentDisposition = null,
                                        mimeType = "video/mp4",
                                        contentLength = -1L,
                                        customFileName = fileName,
                                        customDirPath = if (showInGallery) "Download/Jools/Videos/$cleanVod" else "app_private://TvBoxVideos/$cleanVod",
                                        threadCount = downloadThreads,
                                        vodTitle = cleanVod,
                                        episodeTitle = cleanEp,
                                        siteKey = siteKey.ifBlank { site?.key.orEmpty() },
                                        siteApi = siteApi.ifBlank { site?.effectiveApi.orEmpty() },
                                        vodId = vodId
                                    )
                                    if (downloadDanmaku) {
                                        if (idx == currentEpisodeIndex && currentDanmakuComments.isNotEmpty()) {
                                            danmakuMgr.saveLocalDanmaku(fileName, currentDanmakuComments)
                                            onDanmakuSaved()
                                        } else {
                                            dmTasks.add(Triple(idx, ep.name, fileName))
                                        }
                                    }
                                    enqueued++
                                }
                            }
                            android.widget.Toast.makeText(
                                context,
                                if (enqueued > 0) "已添加 $enqueued 个下载任务到下载管理" else "未能解析到可下载的视频直链",
                                android.widget.Toast.LENGTH_SHORT
                            ).show()
                            isSubmitting = false
                            onDismiss()
                            if (dmTasks.isNotEmpty()) {
                                kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO).launch {
                                    var savedAny = false
                                    for ((pos, taskItem) in dmTasks.withIndex()) {
                                        val (idx, epName, fileName) = taskItem
                                        if (pos > 0) kotlinx.coroutines.delay(250L)
                                        var comments = runCatching { danmakuMgr.autoFetchDanmaku(vodName, epName, idx).second }.getOrNull().orEmpty()
                                        if (comments.isEmpty()) {
                                            kotlinx.coroutines.delay(1200L)
                                            comments = runCatching { danmakuMgr.autoFetchDanmaku(vodName, epName, idx).second }.getOrNull().orEmpty()
                                        }
                                        if (comments.isNotEmpty()) {
                                            danmakuMgr.saveLocalDanmaku(fileName, comments)
                                            savedAny = true
                                        }
                                    }
                                    if (savedAny) {
                                        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                                            onDanmakuSaved()
                                        }
                                    }
                                }
                            }
                        }
                    ) {
                        Text(if (isSubmitting) "解析中..." else "开始下载 (${selectedIndices.size})")
                    }
                }
            }
        }
    }
}

@Composable
private fun TvBoxDownloadedTab(
    items: List<DownloadTaskItem>,
    danmakuMgr: TvBoxDanmakuManager,
    danmakuVersion: Int = 0,
    onDanmakuSaved: () -> Unit = {},
    onPlayDownloaded: (String, List<DownloadTaskItem>, Int) -> Unit,
    onPauseDownload: (DownloadTaskItem) -> Unit,
    onSwitchDownloadSource: (DownloadTaskItem) -> Unit = {},
    onSearchCacheMore: (suspend (String, List<DownloadTaskItem>) -> TvBoxCacheMoreData?)? = null,
    onStartCacheMoreDownload: (suspend (TvBoxCacheMoreData, List<VodEpisode>, Boolean) -> Int)? = null,
    onResumeDownload: (DownloadTaskItem) -> Unit,
    onDeleteDownloaded: (DownloadTaskItem, Boolean) -> Unit,
    onOpenDownloader: () -> Unit,
    modifier: Modifier = Modifier
) {
    val dlScope = rememberCoroutineScope()
    val dlContext = LocalContext.current
    var pendingDeleteItem by remember { mutableStateOf<DownloadTaskItem?>(null) }
    var deleteLocalFile by remember { mutableStateOf(true) }
    var fetchingDanmakuItemIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var manualDanmakuTarget by remember { mutableStateOf<Triple<String, String, DownloadTaskItem>?>(null) }
    var pendingDeleteDanmaku by remember { mutableStateOf<Pair<String, DownloadTaskItem>?>(null) }
    var expandedFolders by remember { mutableStateOf<Set<String>>(emptySet()) }
    var folderMenuTarget by remember { mutableStateOf<String?>(null) }
    var pendingDeleteFolder by remember { mutableStateOf<Pair<String, List<DownloadTaskItem>>?>(null) }
    var loadingCacheMoreFolder by remember { mutableStateOf<String?>(null) }
    var cacheMoreData by remember { mutableStateOf<TvBoxCacheMoreData?>(null) }
    var deleteFolderLocalFiles by remember { mutableStateOf(true) }

    fun fmtBytes(b: Long): String = when {
        b >= 1024L * 1024L * 1024L -> String.format(Locale.US, "%.2f GB", b / (1024.0 * 1024.0 * 1024.0))
        b >= 1024L * 1024L -> String.format(Locale.US, "%.1f MB", b / (1024.0 * 1024.0))
        b >= 1024L -> String.format(Locale.US, "%.0f KB", b / 1024.0)
        else -> "${b} B"
    }

    fun resolveShowFolder(item: DownloadTaskItem): String {
        if (item.vodTitle.isNotBlank()) return item.vodTitle
        val dirTail = item.customDirPath?.trim()?.trim('/')?.substringAfterLast('/')?.trim().orEmpty()
        if (dirTail.isNotBlank() && !dirTail.equals("Videos", ignoreCase = true) && !dirTail.equals("Jools", ignoreCase = true)) {
            return dirTail
        }
        val base = item.fileName.substringBeforeLast('.')
        return if (base.contains('_')) base.substringBeforeLast('_') else base
    }

    val pendingItems = remember(items) {
        items.filter { it.status != DownloadStatus.COMPLETED || it.savedUri.isNullOrBlank() }
    }
    val completedItems = remember(items) {
        items.filter { it.status == DownloadStatus.COMPLETED && !it.savedUri.isNullOrBlank() }
    }
    fun extractEpOrder(item: DownloadTaskItem): Int {
        val epText = item.episodeTitle.ifBlank {
            item.fileName.substringBeforeLast('.').substringAfter('_', item.fileName.substringBeforeLast('.'))
        }
        return Regex("\\d+").find(epText)?.value?.toIntOrNull() ?: Int.MAX_VALUE
    }

    val groupedFolders = remember(completedItems) {
        completedItems.groupBy { resolveShowFolder(it) }.entries.map { (folder, list) ->
            folder to list.sortedWith(
                compareBy<DownloadTaskItem>(
                    { extractEpOrder(it) },
                    { it.episodeTitle },
                    { it.createdAtMs }
                )
            )
        }
    }

    Column(modifier = modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "下载管理 (${items.size})",
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold
            )
            TextButton(onClick = onOpenDownloader) {
                Text("浏览器下载", fontSize = 12.5.sp)
            }
        }

        if (items.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(
                        imageVector = Icons.Rounded.Download,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                        modifier = Modifier.size(36.dp)
                    )
                    Text("暂无下载任务或已下载视频", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.5.sp)
                    Text("在播放器倍速左侧点击下载按钮即可缓存", color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f), fontSize = 11.5.sp)
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (pendingItems.isNotEmpty()) {
                    item(key = "__hdr_pending__") {
                        Text(
                            text = "进行中 / 未完成 (${pendingItems.size})",
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(vertical = 2.dp)
                        )
                    }
                    items(pendingItems, key = { "pending_${it.id}" }) { item ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                FilePreviewThumbnail(
                                    fileName = item.fileName,
                                    localUri = item.savedUri,
                                    size = 38.dp,
                                    cornerRadius = 8.dp,
                                    isFailed = item.status == DownloadStatus.FAILED
                                )
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(
                                        text = item.fileName,
                                        fontSize = 13.5.sp,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    val sizeText = buildString {
                                        if (item.downloadedBytes > 0L || item.totalBytes > 0L) {
                                            if (item.totalBytes > 0L) {
                                                append("${fmtBytes(item.downloadedBytes)} / ${fmtBytes(item.totalBytes)}")
                                            } else {
                                                append(fmtBytes(item.downloadedBytes))
                                            }
                                        }
                                        if (item.status == DownloadStatus.DOWNLOADING && item.speedBytesPerSec > 0L) {
                                            if (isNotEmpty()) append(" · ")
                                            append("${fmtBytes(item.speedBytesPerSec)}/s")
                                        }
                                    }
                                    val statusText = when (item.status) {
                                        DownloadStatus.DOWNLOADING -> if (!item.errorMessage.isNullOrBlank()) {
                                            item.errorMessage!!
                                        } else if (item.totalBytes > 0L) {
                                            val pct = ((item.downloadedBytes * 100L) / item.totalBytes).coerceIn(0L, 100L)
                                            "下载中 $pct%"
                                        } else "下载中"
                                        DownloadStatus.PAUSED -> "已暂停"
                                        DownloadStatus.FAILED -> if (item.errorMessage == "暂无有效下载源，请换个时间再试") item.errorMessage!! else "下载失败${if (!item.errorMessage.isNullOrBlank()) ": ${item.errorMessage}" else ""}"
                                        DownloadStatus.CANCELLED -> "未完成"
                                        DownloadStatus.COMPLETED -> "已完成"
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = statusText,
                                            fontSize = 11.5.sp,
                                            color = if (item.status == DownloadStatus.FAILED) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false)
                                        )
                                        if (sizeText.isNotBlank()) {
                                            Text(text = sizeText, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                                        }
                                    }
                                    if (item.status == DownloadStatus.DOWNLOADING || item.status == DownloadStatus.PAUSED) {
                                        if (item.totalBytes > 0L) {
                                            val frac = (item.downloadedBytes.toFloat() / item.totalBytes.toFloat()).coerceIn(0f, 1f)
                                            LinearProgressIndicator(
                                                progress = { frac },
                                                modifier = Modifier.fillMaxWidth().height(3.5.dp).clip(RoundedCornerShape(2.dp))
                                            )
                                        } else if (item.status == DownloadStatus.DOWNLOADING) {
                                            LinearProgressIndicator(
                                                modifier = Modifier.fillMaxWidth().height(3.5.dp).clip(RoundedCornerShape(2.dp))
                                            )
                                        }
                                    }
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    IconButton(
                                        onClick = { onSwitchDownloadSource(item) },
                                        modifier = Modifier.size(36.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.SwapHoriz,
                                            contentDescription = "换源下载",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(17.dp)
                                        )
                                    }
                                    if (item.status == DownloadStatus.DOWNLOADING) {
                                        IconButton(
                                            onClick = { onPauseDownload(item) },
                                            modifier = Modifier.size(36.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Pause,
                                                contentDescription = "暂停",
                                                modifier = Modifier.size(17.dp)
                                            )
                                        }
                                    } else {
                                        IconButton(
                                            onClick = { onResumeDownload(item) },
                                            modifier = Modifier.size(36.dp)
                                        ) {
                                            Icon(
                                                imageVector = if (item.status == DownloadStatus.FAILED) Icons.Rounded.Refresh else Icons.Rounded.PlayArrow,
                                                contentDescription = if (item.status == DownloadStatus.FAILED) "重试" else "继续",
                                                modifier = Modifier.size(17.dp)
                                            )
                                        }
                                    }
                                    IconButton(
                                        onClick = {
                                            deleteLocalFile = true
                                            pendingDeleteItem = item
                                        },
                                        modifier = Modifier.size(36.dp)
                                    ) {
                                        Icon(Icons.Rounded.Delete, contentDescription = "删除", modifier = Modifier.size(17.dp))
                                    }
                                }
                            }
                        }
                    }
                }

                if (groupedFolders.isNotEmpty()) {
                    item(key = "__hdr_done__") {
                        Text(
                            text = "已下载 · 剧集文件夹 (${groupedFolders.size})",
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(top = 4.dp, bottom = 2.dp)
                        )
                    }
                    items(groupedFolders, key = { "folder_${it.first}" }) { (folderName, folderItems) ->
                        val isExpanded = folderName in expandedFolders
                        val totalSize = folderItems.sumOf { maxOf(it.totalBytes, it.downloadedBytes, 0L) }
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Box(modifier = Modifier.fillMaxWidth()) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .combinedClickable(
                                                onClick = {
                                                    expandedFolders = if (folderName in expandedFolders) {
                                                        expandedFolders - folderName
                                                    } else {
                                                        expandedFolders + folderName
                                                    }
                                                },
                                                onLongClick = {
                                                    folderMenuTarget = folderName
                                                }
                                            )
                                            .padding(horizontal = 12.dp, vertical = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Folder,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(26.dp)
                                    )
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(
                                            text = folderName,
                                            fontSize = 14.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "共 ${folderItems.size} 集${if (totalSize > 0L) " · ${fmtBytes(totalSize)}" else ""}",
                                            fontSize = 11.5.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Icon(
                                        imageVector = if (isExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    }
                                    DropdownMenu(
                                        expanded = folderMenuTarget == folderName,
                                        onDismissRequest = { folderMenuTarget = null }
                                    ) {
                                        DropdownMenuItem(
                                            text = { Text("删除整部影片", color = MaterialTheme.colorScheme.error, maxLines = 1) },
                                            leadingIcon = {
                                                Icon(
                                                    imageVector = Icons.Rounded.Delete,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.error
                                                )
                                            },
                                            onClick = {
                                                folderMenuTarget = null
                                                deleteFolderLocalFiles = true
                                                pendingDeleteFolder = folderName to folderItems
                                            }
                                        )
                                    }
                                }
                                if (isExpanded) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(start = 12.dp, end = 12.dp, bottom = 10.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        folderItems.forEachIndexed { idx, epItem ->
                                            val hasDm = remember(epItem.fileName, epItem.status, danmakuVersion) { danmakuMgr.hasLocalDanmaku(epItem.fileName) }
                                            val epTitle = epItem.episodeTitle.ifBlank {
                                                epItem.fileName.substringBeforeLast('.').substringAfter('_', epItem.fileName.substringBeforeLast('.'))
                                            }
                                            Surface(
                                                onClick = { onPlayDownloaded(folderName, folderItems, idx) },
                                                shape = RoundedCornerShape(10.dp),
                                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                ) {
                                                    FilePreviewThumbnail(
                                                        fileName = epItem.fileName,
                                                        localUri = epItem.savedUri,
                                                        size = 38.dp,
                                                        cornerRadius = 8.dp
                                                    )
                                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                                        Text(
                                                            text = epTitle,
                                                            fontSize = 13.5.sp,
                                                            fontWeight = FontWeight.Medium,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                                            val sz = maxOf(epItem.totalBytes, epItem.downloadedBytes)
                                                            if (sz > 0L) {
                                                                Text(fmtBytes(sz), fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                                            }
                                                        }
                                                    }
                                                    val isFetchingThis = epItem.id in fetchingDanmakuItemIds
                                                    Box(
                                                        contentAlignment = Alignment.Center,
                                                        modifier = Modifier
                                                            .size(26.dp)
                                                            .clip(CircleShape)
                                                            .then(
                                                                when {
                                                                    isFetchingThis -> Modifier
                                                                    hasDm -> Modifier.background(MaterialTheme.colorScheme.primary)
                                                                    else -> Modifier.border(
                                                                        width = 1.2.dp,
                                                                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                                                                        shape = CircleShape
                                                                    )
                                                                }
                                                            )
                                                            .clickable(enabled = !isFetchingThis) {
                                                                if (hasDm) {
                                                                    pendingDeleteDanmaku = epTitle to epItem
                                                                } else {
                                                                    fetchingDanmakuItemIds = fetchingDanmakuItemIds + epItem.id
                                                                    dlScope.launch {
                                                                        val res = runCatching {
                                                                            danmakuMgr.autoFetchDanmaku(folderName, epTitle, idx)
                                                                        }.getOrNull()
                                                                        val comments = res?.second.orEmpty()
                                                                        if (comments.isNotEmpty()) {
                                                                            danmakuMgr.saveLocalDanmaku(epItem.fileName, comments)
                                                                            onDanmakuSaved()
                                                                            android.widget.Toast.makeText(dlContext, "已下载 ${comments.size} 条弹幕", android.widget.Toast.LENGTH_SHORT).show()
                                                                        } else {
                                                                            manualDanmakuTarget = Triple(folderName, epTitle, epItem)
                                                                        }
                                                                        fetchingDanmakuItemIds = fetchingDanmakuItemIds - epItem.id
                                                                    }
                                                                }
                                                            }
                                                    ) {
                                                        if (isFetchingThis) {
                                                            CircularProgressIndicator(
                                                                strokeWidth = 1.8.dp,
                                                                modifier = Modifier.size(24.dp)
                                                            )
                                                        }
                                                        Text(
                                                            text = "弹",
                                                            fontSize = 11.sp,
                                                            fontWeight = if (hasDm) FontWeight.SemiBold else FontWeight.Normal,
                                                            color = if (hasDm && !isFetchingThis) {
                                                                MaterialTheme.colorScheme.onPrimary
                                                            } else {
                                                                MaterialTheme.colorScheme.onSurfaceVariant
                                                            }
                                                        )
                                                    }
                                                    IconButton(
                                                        onClick = {
                                                            deleteLocalFile = true
                                                            pendingDeleteItem = epItem
                                                        },
                                                        modifier = Modifier.size(28.dp)
                                                    ) {
                                                        Icon(Icons.Rounded.Delete, contentDescription = "删除", modifier = Modifier.size(16.dp))
                                                    }
                                                }
                                            }
                                        }
                                        if (onSearchCacheMore != null) {
                                            val isSearchingThis = loadingCacheMoreFolder == folderName
                                            Surface(
                                                onClick = {
                                                    if (loadingCacheMoreFolder == null) {
                                                        loadingCacheMoreFolder = folderName
                                                        dlScope.launch {
                                                            val res = runCatching { onSearchCacheMore(folderName, folderItems) }.getOrNull()
                                                            loadingCacheMoreFolder = null
                                                            if (res != null) {
                                                                cacheMoreData = res
                                                            } else {
                                                                android.widget.Toast.makeText(dlContext, "暂未搜到该剧集在线信息", android.widget.Toast.LENGTH_SHORT).show()
                                                            }
                                                        }
                                                    }
                                                },
                                                shape = RoundedCornerShape(8.dp),
                                                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.09f),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(top = 4.dp)
                                                    .height(32.dp)
                                            ) {
                                                Row(
                                                    modifier = Modifier.fillMaxSize(),
                                                    horizontalArrangement = Arrangement.Center,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    if (isSearchingThis) {
                                                        CircularProgressIndicator(strokeWidth = 1.6.dp, modifier = Modifier.size(13.dp))
                                                        Spacer(modifier = Modifier.width(6.dp))
                                                        Text("正在搜索剧集...", fontSize = 12.sp, color = MaterialTheme.colorScheme.primary, maxLines = 1)
                                                    } else {
                                                        Icon(
                                                            imageVector = Icons.Rounded.Download,
                                                            contentDescription = null,
                                                            tint = MaterialTheme.colorScheme.primary,
                                                            modifier = Modifier.size(14.dp)
                                                        )
                                                        Spacer(modifier = Modifier.width(5.dp))
                                                        Text("缓存更多剧集", fontSize = 12.sp, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.primary, maxLines = 1)
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    cacheMoreData?.let { cData ->
        var selectedEpIndices by remember(cData) { mutableStateOf(emptySet<Int>()) }
        var dlDanmaku by remember(cData) { mutableStateOf(true) }
        var isSubmittingMore by remember(cData) { mutableStateOf(false) }
        val uncachedIndices = remember(cData) {
            cData.episodes.indices.filter { idx ->
                val k = idx.let {
                    val raw = cData.episodes[it].name.trim().lowercase()
                    val num = Regex("\\d+").find(raw)?.value?.toIntOrNull()
                    if (num != null) "ep_$num" else raw
                }
                k !in cData.cachedEpKeys
            }
        }
        val maxCacheMoreHeight = (LocalConfiguration.current.screenHeightDp * 0.88f).dp.coerceAtMost(520.dp)
        Dialog(
            onDismissRequest = { if (!isSubmittingMore) cacheMoreData = null },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 6.dp,
                modifier = Modifier
                    .fillMaxWidth(0.92f)
                    .widthIn(max = 640.dp)
                    .heightIn(max = maxCacheMoreHeight)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = cData.folderName,
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = { if (!isSubmittingMore) cacheMoreData = null }, modifier = Modifier.size(30.dp)) {
                            Icon(Icons.Rounded.Close, contentDescription = "关闭", modifier = Modifier.size(18.dp))
                        }
                    }
                    val metaText = listOf(cData.detail.item.vodYear, cData.detail.item.vodArea, cData.detail.item.vodRemarks)
                        .filter { it.isNotBlank() }.joinToString(" · ")
                    if (metaText.isNotBlank() || cData.detail.item.vodContent.isNotBlank()) {
                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            if (metaText.isNotBlank()) {
                                Text(metaText, fontSize = 11.5.sp, color = MaterialTheme.colorScheme.primary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            if (cData.detail.item.vodContent.isNotBlank()) {
                                Text(cData.detail.item.vodContent, fontSize = 11.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                    Surface(
                        onClick = { dlDanmaku = !dlDanmaku },
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(checked = dlDanmaku, onCheckedChange = { dlDanmaku = it })
                            Text("同时下载弹幕", fontSize = 13.5.sp, fontWeight = FontWeight.Medium)
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "已选 ${selectedEpIndices.size} / ${cData.episodes.size} 集",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        TextButton(
                            enabled = uncachedIndices.isNotEmpty(),
                            onClick = {
                                selectedEpIndices = if (selectedEpIndices.size >= uncachedIndices.size) emptySet() else uncachedIndices.toSet()
                            }
                        ) {
                            Text(
                                when {
                                    uncachedIndices.isEmpty() -> "已全部缓存"
                                    selectedEpIndices.size >= uncachedIndices.size -> "取消全选"
                                    else -> "全选未缓存"
                                },
                                fontSize = 12.5.sp
                            )
                        }
                    }
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false)
                            .isolatedVerticalBounce()
                            .heightIn(max = 240.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(cData.episodes.size) { idx ->
                            val ep = cData.episodes[idx]
                            val epKey = run {
                                val raw = ep.name.trim().lowercase()
                                val num = Regex("\\d+").find(raw)?.value?.toIntOrNull()
                                if (num != null) "ep_$num" else raw
                            }
                            val isCached = epKey in cData.cachedEpKeys
                            val checked = !isCached && selectedEpIndices.contains(idx)
                            Surface(
                                onClick = {
                                    if (isCached) {
                                        android.widget.Toast.makeText(dlContext, "「${ep.name}」已存在下载记录", android.widget.Toast.LENGTH_SHORT).show()
                                    } else {
                                        selectedEpIndices = if (checked) selectedEpIndices - idx else selectedEpIndices + idx
                                    }
                                },
                                shape = RoundedCornerShape(10.dp),
                                color = when {
                                    isCached -> MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.55f)
                                    checked -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                                    else -> MaterialTheme.colorScheme.surfaceContainerLow
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Checkbox(
                                        checked = checked,
                                        enabled = !isCached,
                                        onCheckedChange = {
                                            if (!isCached) {
                                                selectedEpIndices = if (checked) selectedEpIndices - idx else selectedEpIndices + idx
                                            }
                                        }
                                    )
                                    Text(
                                        text = ep.name,
                                        fontSize = 13.5.sp,
                                        color = if (isCached) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (isCached) {
                                        Text(
                                            text = "已存在",
                                            fontSize = 11.sp,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(onClick = { cacheMoreData = null }, enabled = !isSubmittingMore) {
                            Text("取消")
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            enabled = selectedEpIndices.isNotEmpty() && !isSubmittingMore && onStartCacheMoreDownload != null,
                            onClick = {
                                val epsToDl = selectedEpIndices.sorted().mapNotNull { cData.episodes.getOrNull(it) }
                                cacheMoreData = null
                                android.widget.Toast.makeText(
                                    dlContext,
                                    "已提交 ${epsToDl.size} 集，正在后台测速选源下载",
                                    android.widget.Toast.LENGTH_SHORT
                                ).show()
                                dlScope.launch {
                                    runCatching { onStartCacheMoreDownload?.invoke(cData, epsToDl, dlDanmaku) }
                                }
                            }
                        ) {
                            Text("开始下载 (${selectedEpIndices.size})")
                        }
                    }
                }
            }
        }
    }

    manualDanmakuTarget?.let { (folderName, _, targetItem) ->
        TvBoxDanmakuSearchDialog(
            initialKeyword = folderName,
            danmakuMgr = danmakuMgr,
            onDismiss = { manualDanmakuTarget = null },
            onEpisodeBound = { anime, ep, _ ->
                danmakuMgr.saveSeriesDanmakuBinding(
                    vodTitle = folderName,
                    animeId = anime.animeId,
                    animeTitle = anime.title,
                    pickedDanmakuEpNum = ep.episodeNumber,
                    vodEpisodeName = targetItem.episodeTitle.ifBlank { targetItem.fileName },
                    vodEpisodeIndex = 0
                )
            },
            onPicked = { _, comments ->
                if (comments.isNotEmpty()) {
                    danmakuMgr.saveLocalDanmaku(targetItem.fileName, comments)
                    onDanmakuSaved()
                    android.widget.Toast.makeText(dlContext, "已保存 ${comments.size} 条弹幕到本地", android.widget.Toast.LENGTH_SHORT).show()
                }
                manualDanmakuTarget = null
            }
        )
    }

    pendingDeleteDanmaku?.let { (epTitle, targetItem) ->
        AlertDialog(
            onDismissRequest = { pendingDeleteDanmaku = null },
            title = { Text("删除弹幕") },
            text = { Text("确定要删除「${epTitle}」的本地弹幕吗？") },
            confirmButton = {
                TextButton(onClick = {
                    danmakuMgr.deleteLocalDanmaku(targetItem.fileName)
                    onDanmakuSaved()
                    pendingDeleteDanmaku = null
                }) {
                    Text("删除", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteDanmaku = null }) {
                    Text("取消")
                }
            }
        )
    }

    pendingDeleteItem?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDeleteItem = null },
            title = { Text("确认删除") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("确定要删除「${target.fileName}」吗？")
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.clickable { deleteLocalFile = !deleteLocalFile }
                    ) {
                        Checkbox(checked = deleteLocalFile, onCheckedChange = { deleteLocalFile = it })
                        Text("同时删除本地文件", fontSize = 13.5.sp)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    onDeleteDownloaded(target, deleteLocalFile)
                    pendingDeleteItem = null
                }) {
                    Text("删除", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteItem = null }) {
                    Text("取消")
                }
            }
        )
    }

    pendingDeleteFolder?.let { (folderName, folderItems) ->
        AlertDialog(
            onDismissRequest = { pendingDeleteFolder = null },
            title = { Text("确认删除整部影片") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("确定要批量删除「${folderName}」的全部 ${folderItems.size} 集吗？")
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.clickable { deleteFolderLocalFiles = !deleteFolderLocalFiles }
                    ) {
                        Checkbox(checked = deleteFolderLocalFiles, onCheckedChange = { deleteFolderLocalFiles = it })
                        Text("同时删除本地视频及弹幕文件", fontSize = 13.5.sp)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    folderItems.forEach { ep ->
                        if (deleteFolderLocalFiles) {
                            danmakuMgr.deleteLocalDanmaku(ep.fileName)
                        }
                        onDeleteDownloaded(ep, deleteFolderLocalFiles)
                    }
                    expandedFolders = expandedFolders - folderName
                    onDanmakuSaved()
                    pendingDeleteFolder = null
                }) {
                    Text("确认删除", color = MaterialTheme.colorScheme.error, maxLines = 1)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteFolder = null }) {
                    Text("取消", maxLines = 1)
                }
            }
        )
    }
}

@Composable
private fun TvBoxSearchResultsPage(
    keyword: String,
    items: List<VodItem>,
    isSearching: Boolean,
    isProbingMetrics: Boolean = false,
    searchThreads: Int,
    isTablet: Boolean,
    gridState: LazyGridState = rememberLazyGridState(),
    selectedSiteKey: String = "",
    onSelectSiteKey: (String) -> Unit = {},
    onBackToLibrary: () -> Unit,
    onClickItem: (VodItem) -> Unit,
    onShowLogs: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    var showSiteFilterMenu by remember { mutableStateOf(false) }
    val siteOptions = remember(items) {
        items.groupBy { it.siteKey to it.siteName }
            .map { (keyPair, list) -> Triple(keyPair.first, keyPair.second.ifBlank { keyPair.first }, list.size) }
    }
    val filteredItems = remember(items, selectedSiteKey) {
        if (selectedSiteKey.isEmpty()) items else items.filter { it.siteKey == selectedSiteKey }
    }
    val activeFilterLabel = remember(selectedSiteKey, siteOptions, items.size) {
        if (selectedSiteKey.isEmpty()) "全部站点"
        else siteOptions.firstOrNull { it.first == selectedSiteKey }?.second ?: "全部站点"
    }

    Column(modifier = modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box {
                FilterChip(
                    selected = true,
                    onClick = { showSiteFilterMenu = true },
                    label = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = activeFilterLabel,
                                fontSize = 12.sp,
                                maxLines = 1
                            )
                            Icon(
                                Icons.Rounded.ArrowDropDown,
                                contentDescription = "筛选站点",
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                )
                DropdownMenu(
                    expanded = showSiteFilterMenu,
                    onDismissRequest = { showSiteFilterMenu = false }
                ) {
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = "全部站点 (${items.size})",
                                fontWeight = if (selectedSiteKey.isEmpty()) FontWeight.Bold else FontWeight.Normal,
                                maxLines = 1
                            )
                        },
                        onClick = {
                            onSelectSiteKey("")
                            showSiteFilterMenu = false
                        }
                    )
                    siteOptions.forEach { (sKey, sName, sCount) ->
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = "$sName ($sCount)",
                                    fontWeight = if (selectedSiteKey == sKey) FontWeight.Bold else FontWeight.Normal,
                                    maxLines = 1
                                )
                            },
                            onClick = {
                                onSelectSiteKey(sKey)
                                showSiteFilterMenu = false
                            }
                        )
                    }
                }
            }
            Text(
                text = "搜索结果：$keyword",
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
                maxLines = 1,
                modifier = Modifier
                    .weight(1f)
                    .basicMarquee()
            )

        }

        if (!isSearching && items.isNotEmpty()) {
            Text(
                text = "共 ${filteredItems.size} 条",
                fontSize = 11.5.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 2.dp)
            )
        }

        if (isSearching && items.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    CircularProgressIndicator(modifier = Modifier.size(30.dp), strokeWidth = 2.6.dp)
                    Text("正在搜索中...", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        } else if (filteredItems.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("未找到「$keyword」相关影片", fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            LazyVerticalGrid(
                state = gridState,
                columns = if (isTablet) GridCells.Adaptive(minSize = 136.dp) else GridCells.Fixed(3),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(filteredItems, key = { "${it.siteKey}_${it.vodId}_${it.vodName}" }) { item ->
                    Card(
                        onClick = { onClickItem(item) },
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
                    ) {
                        Column {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(0.72f)
                            ) {
                                TvBoxPosterImage(
                                    url = item.vodPic,
                                    contentDescription = item.vodName,
                                    modifier = Modifier.fillMaxSize()
                                )
                                if (item.vodRemarks.isNotBlank()) {
                                    Surface(
                                        color = Color.Black.copy(alpha = 0.68f),
                                        shape = RoundedCornerShape(6.dp),
                                        modifier = Modifier
                                            .align(Alignment.BottomStart)
                                            .padding(5.dp)
                                    ) {
                                        Text(
                                            text = item.vodRemarks,
                                            color = Color.White,
                                            fontSize = 9.5.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                                if (item.resolutionLabel.isNotBlank()) {
                                    Surface(
                                        color = if (item.resolutionLabel == "4K" || item.resolutionLabel == "1080P") {
                                            Color(0xCC1E6FE6)
                                        } else {
                                            Color.Black.copy(alpha = 0.68f)
                                        },
                                        shape = RoundedCornerShape(6.dp),
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(5.dp)
                                    ) {
                                        Text(
                                            text = item.resolutionLabel,
                                            color = Color.White,
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                            Column(modifier = Modifier.padding(horizontal = 7.dp, vertical = 6.dp)) {
                                Text(
                                    text = item.vodName,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = item.siteName,
                                    fontSize = 10.sp,
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (item.speedKbps > 0.0 || (!isProbingMetrics && item.latencyMs > 0) || (isProbingMetrics && item.siteKey != "__douban_hot__")) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        if (item.speedKbps > 0.0) {
                                            val rateText = if (item.speedKbps >= 1024.0) {
                                                String.format(java.util.Locale.US, "%.1fMB/s", item.speedKbps / 1024.0)
                                            } else {
                                                "${item.speedKbps.toInt()}KB/s"
                                            }
                                            val rateColor = when {
                                                item.speedKbps >= 1024.0 -> Color(0xFF2E9E5B)
                                                item.speedKbps >= 300.0 -> Color(0xFFD9822B)
                                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                                            }
                                            Text(
                                                text = rateText,
                                                fontSize = 9.sp,
                                                color = rateColor,
                                                maxLines = 1
                                            )
                                            if (item.latencyMs > 0) {
                                                val latText = if (item.latencyMs >= 1000) {
                                                    String.format(java.util.Locale.US, "%.1fs", item.latencyMs / 1000f)
                                                } else {
                                                    "${item.latencyMs}ms"
                                                }
                                                val latColor = when {
                                                    item.latencyMs < 600 -> Color(0xFF2E9E5B)
                                                    item.latencyMs < 1500 -> Color(0xFFD9822B)
                                                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                                                }
                                                Text(
                                                    text = latText,
                                                    fontSize = 9.sp,
                                                    color = latColor,
                                                    maxLines = 1
                                                )
                                            }
                                        } else if (isProbingMetrics && item.siteKey != "__douban_hot__") {
                                            Text(
                                                text = "测速中",
                                                fontSize = 9.sp,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1
                                            )
                                        } else if (item.latencyMs > 0) {
                                            val latText = if (item.latencyMs >= 1000) {
                                                String.format(java.util.Locale.US, "%.1fs", item.latencyMs / 1000f)
                                            } else {
                                                "${item.latencyMs}ms"
                                            }
                                            val latColor = when {
                                                item.latencyMs < 600 -> Color(0xFF2E9E5B)
                                                item.latencyMs < 1500 -> Color(0xFFD9822B)
                                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                                            }
                                            Text(
                                                text = latText,
                                                fontSize = 9.sp,
                                                color = latColor,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}


private object TvBoxDownloadNoticePrefs {
    @Volatile
    private var shownThisLaunch = false
    private const val PREF_NAME = "jools_tvbox_prefs"
    private const val KEY_DISMISSED_FOREVER = "tvbox_download_notice_dismissed_forever"

    fun shouldShow(context: android.content.Context): Boolean {
        val prefs = context.getSharedPreferences(PREF_NAME, android.content.Context.MODE_PRIVATE)
        if (prefs.getBoolean(KEY_DISMISSED_FOREVER, false) || shownThisLaunch) {
            return false
        }
        shownThisLaunch = true
        return true
    }

    fun dismissForever(context: android.content.Context) {
        context.getSharedPreferences(PREF_NAME, android.content.Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_DISMISSED_FOREVER, true)
            .apply()
    }
}


private data class TvBoxCacheMoreData(
    val folderName: String,
    val detail: VodDetail,
    val episodes: List<VodEpisode>,
    val rankedCandidates: List<VodItem>,
    val sites: List<TvBoxSite>,
    val cachedEpKeys: Set<String>
)
