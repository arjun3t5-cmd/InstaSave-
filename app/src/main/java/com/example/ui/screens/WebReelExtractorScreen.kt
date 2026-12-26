package com.example.ui.screens

import android.annotation.SuppressLint
import android.net.Uri
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.R
import com.example.data.model.ResolvedReel
import com.example.data.network.ReelUrlParser
import com.example.ui.components.GradientActionButton
import com.example.ui.theme.CoralPrimary
import org.json.JSONObject

private class ReelJsBridge(
    private val onVideoFound: (videoUrl: String, posterUrl: String?, title: String?) -> Unit
) {
    @JavascriptInterface
    fun reportMedia(json: String) {
        runCatching {
            val obj = JSONObject(json)
            val videoUrl = obj.optString("videoUrl").trim()
            val posterUrl = obj.optString("posterUrl").trim().ifBlank { null }
            val title = obj.optString("title").trim().ifBlank { null }
            if (videoUrl.startsWith("https://")) {
                onVideoFound(videoUrl, posterUrl, title)
            }
        }
    }
}

private fun cleanCdnVideoUrl(rawUrl: String): String {
    return runCatching {
        val uri = Uri.parse(rawUrl)
        val params = uri.queryParameterNames
        if (params.contains("bytestart") || params.contains("byteend")) {
            val builder = uri.buildUpon().clearQuery()
            for (name in params) {
                if (name != "bytestart" && name != "byteend") {
                    uri.getQueryParameter(name)?.let { builder.appendQueryParameter(name, it) }
                }
            }
            builder.build().toString()
        } else {
            rawUrl
        }
    }.getOrDefault(rawUrl)
}

private fun looksLikeVideoStream(url: String): Boolean {
    val lower = url.lowercase()
    if (!lower.startsWith("https://")) return false
    if (lower.contains(".m3u8") || lower.contains("blob:")) return false
    return lower.contains(".mp4") &&
        (lower.contains("cdninstagram.com") ||
            lower.contains("fbcdn.net") ||
            lower.contains("video"))
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun WebReelExtractorScreen(
    initialUrl: String,
    onBack: () -> Unit,
    onDownloadCaptured: (ResolvedReel) -> Unit,
    modifier: Modifier = Modifier
) {
    val safeStartUrl = remember(initialUrl) {
        val parsed = ReelUrlParser.parse(initialUrl)
        parsed?.normalizedUrl ?: "https://www.instagram.com/reels/"
    }

    var currentUrl by remember { mutableStateOf(safeStartUrl) }
    var loadProgress by remember { mutableIntStateOf(0) }
    var capturedVideoUrl by remember { mutableStateOf<String?>(null) }
    var capturedPosterUrl by remember { mutableStateOf<String?>(null) }
    var capturedTitle by remember { mutableStateOf<String?>(null) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }

    BackHandler {
        val wv = webViewRef
        if (wv != null && wv.canGoBack()) {
            wv.goBack()
        } else {
            onBack()
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            runCatching {
                webViewRef?.stopLoading()
                webViewRef?.destroy()
            }
            webViewRef = null
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Top browser bar
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            tonalElevation = 2.dp
        ) {
            Column(modifier = Modifier.statusBarsPadding()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("browser_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Reel Browser",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = currentUrl,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(
                        onClick = {
                            capturedVideoUrl = null
                            webViewRef?.reload()
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Reload page"
                        )
                    }
                }
                if (loadProgress in 1..99) {
                    LinearProgressIndicator(
                        progress = { loadProgress / 100f },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(2.5.dp),
                        color = CoralPrimary
                    )
                }
            }
        }

        // Main WebView container
        Box(modifier = Modifier.weight(1f)) {
            AndroidView(
                factory = { ctx ->
                    WebView(ctx).apply {
                        val cm = CookieManager.getInstance()
                        cm.setAcceptCookie(true)
                        cm.setAcceptThirdPartyCookies(this, true)

                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        settings.mediaPlaybackRequiresUserGesture = false
                        settings.loadWithOverviewMode = true
                        settings.useWideViewPort = true
                        settings.userAgentString =
                            "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"

                        val bridge = ReelJsBridge { rawVideo, poster, title ->
                            val clean = cleanCdnVideoUrl(rawVideo)
                            post {
                                if (ReelUrlParser.isSafeHttpsUrl(clean)) {
                                    capturedVideoUrl = clean
                                    if (!poster.isNullOrBlank()) capturedPosterUrl = poster
                                    if (!title.isNullOrBlank()) capturedTitle = title
                                }
                            }
                        }
                        addJavascriptInterface(bridge, "ReelVaultBridge")

                        webChromeClient = object : WebChromeClient() {
                            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                loadProgress = newProgress
                            }
                        }

                        webViewClient = object : WebViewClient() {
                            override fun onPageFinished(view: WebView?, url: String?) {
                                super.onPageFinished(view, url)
                                if (!url.isNullOrBlank()) currentUrl = url
                                injectVideoSniffer(view)
                            }

                            override fun shouldInterceptRequest(
                                view: WebView?,
                                request: WebResourceRequest?
                            ): android.webkit.WebResourceResponse? {
                                val reqUrl = request?.url?.toString().orEmpty()
                                if (looksLikeVideoStream(reqUrl)) {
                                    val clean = cleanCdnVideoUrl(reqUrl)
                                    view?.post {
                                        if (capturedVideoUrl != clean && ReelUrlParser.isSafeHttpsUrl(clean)) {
                                            capturedVideoUrl = clean
                                        }
                                    }
                                }
                                return super.shouldInterceptRequest(view, request)
                            }

                            override fun doUpdateVisitedHistory(
                                view: WebView?,
                                url: String?,
                                isReload: Boolean
                            ) {
                                super.doUpdateVisitedHistory(view, url, isReload)
                                if (!url.isNullOrBlank()) {
                                    if (url != currentUrl) {
                                        capturedVideoUrl = null
                                        capturedPosterUrl = null
                                        capturedTitle = null
                                    }
                                    currentUrl = url
                                }
                                injectVideoSniffer(view)
                            }
                        }

                        loadUrl(safeStartUrl)
                        webViewRef = this
                    }
                },
                modifier = Modifier.fillMaxSize()
            )

            // Bottom floating banner when no video captured yet
            if (capturedVideoUrl == null) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.94f),
                    shadowElevation = 6.dp,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(16.dp)
                ) {
                    Text(
                        text = "Play the Reel to detect the MP4 download link automatically",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                    )
                }
            }

            // Floating Download CTA when video detected!
            androidx.compose.animation.AnimatedVisibility(
                visible = capturedVideoUrl != null,
                enter = fadeIn() + slideInVertically { it },
                exit = fadeOut() + slideOutVertically { it },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(16.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    shadowElevation = 10.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Video stream ready to save!",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        if (!capturedTitle.isNullOrBlank()) {
                            Text(
                                text = capturedTitle.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        GradientActionButton(
                            text = "Download Video Now",
                            icon = Icons.Rounded.Download,
                            onClick = {
                                val video = capturedVideoUrl ?: return@GradientActionButton
                                val parsed = ReelUrlParser.parse(currentUrl)
                                val title = capturedTitle?.take(72)
                                    ?: "Reel ${parsed?.shortcode ?: ""}".trim()
                                    .ifBlank { "Instagram Reel" }
                                onDownloadCaptured(
                                    ResolvedReel(
                                        sourceUrl = parsed?.normalizedUrl ?: currentUrl,
                                        shortcode = parsed?.shortcode,
                                        title = title,
                                        caption = capturedTitle.orEmpty(),
                                        authorHandle = "@instagram",
                                        videoUrl = video,
                                        thumbnailUrl = capturedPosterUrl,
                                        mimeType = "video/mp4",
                                        fileSizeBytes = null,
                                        width = null,
                                        height = null,
                                        durationMs = null,
                                        qualityLabel = "HD MP4"
                                    )
                                )
                            },
                            modifier = Modifier.fillMaxWidth(),
                            testTag = "browser_download_captured_button"
                        )
                    }
                }
            }
        }
    }
}

private fun injectVideoSniffer(view: WebView?) {
    val js = """
        (function() {
            if (window.__reelVaultSnifferActive) return;
            window.__reelVaultSnifferActive = true;
            function checkMedia() {
                var ogVideo = document.querySelector('meta[property="og:video"]');
                var ogImage = document.querySelector('meta[property="og:image"]');
                var ogTitle = document.querySelector('meta[property="og:title"], meta[property="og:description"]');
                var poster = ogImage ? ogImage.content : '';
                var title = ogTitle ? ogTitle.content : (document.title || '');
                if (ogVideo && ogVideo.content && ogVideo.content.indexOf('https://') === 0) {
                    window.ReelVaultBridge.reportMedia(JSON.stringify({
                        videoUrl: ogVideo.content,
                        posterUrl: poster,
                        title: title
                    }));
                }
                var videos = document.querySelectorAll('video');
                for (var i = 0; i < videos.length; i++) {
                    var v = videos[i];
                    var src = v.currentSrc || v.src || '';
                    if (!src) {
                        var s = v.querySelector('source');
                        if (s) src = s.src || '';
                    }
                    if (src && src.indexOf('https://') === 0 && src.indexOf('blob:') !== 0) {
                        window.ReelVaultBridge.reportMedia(JSON.stringify({
                            videoUrl: src,
                            posterUrl: v.poster || poster,
                            title: title
                        }));
                        break;
                    }
                }
            }
            checkMedia();
            setInterval(checkMedia, 1200);
        })();
    """.trimIndent()
    view?.evaluateJavascript(js, null)
}
