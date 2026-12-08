package com.example.ui.components

import android.annotation.SuppressLint
import android.graphics.Color as AndroidColor
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner

@Stable
class YouTubePlayerController {
    internal var webView: WebView? = null
    internal var pendingVideoId: String? = null
    internal var currentLoadedVideoId: String? = null
    internal var isReady by mutableStateOf(false)
    var isVideoLoading by mutableStateOf(true)
        internal set
    var isPlaying by mutableStateOf(false)
        internal set
    var currentTimeSeconds by mutableFloatStateOf(0f)
        internal set
    var durationSeconds by mutableFloatStateOf(0f)
        internal set
    var errorCode by mutableStateOf<Int?>(null)
        internal set

    fun play() {
        webView?.evaluateJavascript("if(window.vizmoPlay) vizmoPlay();", null)
    }

    fun pause() {
        webView?.evaluateJavascript("if(window.vizmoPause) vizmoPause();", null)
    }

    fun togglePlayPause() {
        if (isPlaying) pause() else play()
    }

    fun seekTo(seconds: Float) {
        webView?.evaluateJavascript("if(window.vizmoSeek) vizmoSeek($seconds);", null)
    }

    fun setPlaybackRate(rate: Float) {
        webView?.evaluateJavascript("if(window.vizmoSetRate) vizmoSetRate($rate);", null)
    }

    fun loadVideo(videoId: String) {
        val cleanId = videoId.trim()
        if (cleanId.isBlank()) return
        if (currentLoadedVideoId == cleanId && isReady && errorCode == null) return
        errorCode = null
        isVideoLoading = true
        isPlaying = false
        currentTimeSeconds = 0f
        durationSeconds = 0f
        if (!isReady || webView == null) {
            pendingVideoId = cleanId
            return
        }
        currentLoadedVideoId = cleanId
        pendingVideoId = null
        val escapedId = cleanId.replace("\\", "\\\\").replace("'", "\\'")
        webView?.evaluateJavascript("if(window.vizmoLoad) vizmoLoad('$escapedId');", null)
    }

    fun stopAndClear() {
        webView?.evaluateJavascript("if(window.vizmoStop) vizmoStop();", null)
        isVideoLoading = false
        isPlaying = false
        errorCode = null
        currentTimeSeconds = 0f
        durationSeconds = 0f
        pendingVideoId = null
        currentLoadedVideoId = null
    }

    fun resetState() {
        isReady = false
        isVideoLoading = true
        isPlaying = false
        errorCode = null
        currentTimeSeconds = 0f
        durationSeconds = 0f
        pendingVideoId = null
        currentLoadedVideoId = null
    }
}

@Composable
fun rememberYouTubePlayerController(): YouTubePlayerController {
    return remember { YouTubePlayerController() }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun YouTubeIFramePlayer(
    videoId: String,
    controller: YouTubePlayerController,
    modifier: Modifier = Modifier,
    autoplay: Boolean = true,
    loop: Boolean = false,
    showNativeControls: Boolean = false,
    isVerticalShortCrop: Boolean = false,
    onReady: () -> Unit = {},
    onStateChanged: (Boolean) -> Unit = {},
    onEnded: () -> Unit = {},
    onError: (Int) -> Unit = {}
) {
    val context = LocalContext.current
    val appOrigin = remember(context) { "https://${context.packageName}" }
    val latestOnReady by rememberUpdatedState(onReady)
    val latestOnStateChanged by rememberUpdatedState(onStateChanged)
    val latestOnEnded by rememberUpdatedState(onEnded)
    val latestOnError by rememberUpdatedState(onError)

    val initialVideoId = remember { videoId }
    val htmlPayload = remember(
        initialVideoId,
        appOrigin,
        autoplay,
        loop,
        showNativeControls,
        isVerticalShortCrop
    ) {
        buildYouTubeIFrameHtml(
            videoId = initialVideoId,
            appOrigin = appOrigin,
            autoplay = autoplay,
            loop = loop,
            showNativeControls = showNativeControls,
            isVerticalShortCrop = isVerticalShortCrop
        )
    }

    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    val lifecycleOwner = LocalLifecycleOwner.current

    LaunchedEffect(videoId) {
        controller.loadVideo(videoId)
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE,
                Lifecycle.Event.ON_STOP -> {
                    controller.pause()
                    webViewRef?.onPause()
                }
                Lifecycle.Event.ON_RESUME -> {
                    webViewRef?.onResume()
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            webViewRef?.apply {
                evaluateJavascript("if(window.vizmoShutdown) vizmoShutdown();", null)
                stopLoading()
                onPause()
                loadUrl("about:blank")
                removeJavascriptInterface("VizmoBridge")
                (parent as? ViewGroup)?.removeView(this)
                destroy()
            }
            webViewRef = null
            controller.webView = null
            controller.resetState()
        }
    }

    AndroidView(
        factory = { ctx ->
            WebView(ctx).apply {
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
                setBackgroundColor(AndroidColor.BLACK)
                isVerticalScrollBarEnabled = false
                isHorizontalScrollBarEnabled = false
                if (!showNativeControls) {
                    isFocusable = false
                    isFocusableInTouchMode = false
                }

                val currentWebView = this
                CookieManager.getInstance().apply {
                    setAcceptCookie(true)
                    setAcceptThirdPartyCookies(currentWebView, true)
                }

                settings.apply {
                    javaScriptEnabled = true
                    domStorageEnabled = true
                    mediaPlaybackRequiresUserGesture = false
                    loadWithOverviewMode = true
                    useWideViewPort = true
                    setSupportMultipleWindows(false)
                    mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                    cacheMode = WebSettings.LOAD_DEFAULT
                    userAgentString =
                        "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Mobile Safari/537.36"
                }

                webChromeClient = WebChromeClient()
                webViewClient = object : WebViewClient() {
                    override fun shouldOverrideUrlLoading(
                        view: WebView?,
                        request: WebResourceRequest?
                    ): Boolean {
                        // Never redirect users outside Vizmo
                        val url = request?.url?.toString().orEmpty()
                        if (request?.isForMainFrame == false && url.startsWith("https://www.youtube.com/embed/")) {
                            return false
                        }
                        return true
                    }
                }

                addJavascriptInterface(
                    object {
                        @JavascriptInterface
                        fun onPlayerReady() {
                            post {
                                controller.isReady = true
                                controller.errorCode = null
                                val queued = controller.pendingVideoId
                                if (!queued.isNullOrBlank() && queued != initialVideoId) {
                                    controller.loadVideo(queued)
                                } else {
                                    controller.currentLoadedVideoId = initialVideoId
                                    controller.isVideoLoading = false
                                    latestOnReady()
                                }
                            }
                        }

                        @JavascriptInterface
                        fun onStateChange(state: Int) {
                            post {
                                val playing = state == 1
                                controller.isPlaying = playing
                                if (state == 0 || state == 1 || state == 2 || state == 5) {
                                    controller.isVideoLoading = false
                                } else if (state == 3) {
                                    controller.isVideoLoading = true
                                }
                                latestOnStateChanged(playing)
                                if (state == 0) {
                                    latestOnEnded()
                                }
                            }
                        }

                        @JavascriptInterface
                        fun onProgress(currentSec: Float, durationSec: Float) {
                            post {
                                controller.currentTimeSeconds = currentSec
                                if (durationSec > 0f) {
                                    controller.durationSeconds = durationSec
                                }
                            }
                        }

                        @JavascriptInterface
                        fun onError(code: Int) {
                            post {
                                controller.errorCode = code
                                controller.isVideoLoading = false
                                controller.isPlaying = false
                                latestOnError(code)
                            }
                        }
                    },
                    "VizmoBridge"
                )

                loadDataWithBaseURL(
                    "$appOrigin/",
                    htmlPayload,
                    "text/html",
                    "utf-8",
                    "$appOrigin/"
                )
                controller.webView = this
                webViewRef = this
            }
        },
        modifier = modifier.clipToBounds()
    )
}

private fun buildYouTubeIFrameHtml(
    videoId: String,
    appOrigin: String,
    autoplay: Boolean,
    loop: Boolean,
    showNativeControls: Boolean,
    isVerticalShortCrop: Boolean
): String {
    val autoVal = if (autoplay) 1 else 0
    val loopVal = if (loop) 1 else 0
    val controlsVal = if (showNativeControls) 1 else 0
    val playlistParam = if (loop) "&playlist=$videoId" else ""
    val embedSrc =
        "https://www.youtube.com/embed/$videoId" +
            "?enablejsapi=1" +
            "&modestbranding=1" +
            "&rel=0" +
            "&iv_load_policy=3" +
            "&cc_load_policy=0" +
            "&playsinline=1" +
            "&controls=$controlsVal" +
            "&disablekb=1" +
            "&fs=0" +
            "&autoplay=$autoVal" +
            "&loop=$loopVal" +
            playlistParam +
            "&origin=$appOrigin" +
            "&widget_referrer=$appOrigin"

    val containerCss = if (isVerticalShortCrop) {
        """
        .wrap {
            position: fixed;
            inset: 0;
            overflow: hidden;
            background: #000000;
            display: flex;
            align-items: center;
            justify-content: center;
        }
        #player {
            width: 177.78vh;
            height: 100vh;
            min-width: 100vw;
            min-height: 56.25vw;
            border: 0;
        }
        """.trimIndent()
    } else {
        """
        .wrap {
            position: fixed;
            inset: 0;
            background: #000000;
        }
        #player {
            width: 100%;
            height: 100%;
            border: 0;
        }
        """.trimIndent()
    }

    return """
        <!DOCTYPE html>
        <html>
        <head>
            <meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no">
            <meta name="referrer" content="strict-origin-when-cross-origin">
            <style>
                * { margin: 0; padding: 0; box-sizing: border-box; }
                html, body { width: 100%; height: 100%; background: #000000; overflow: hidden; }
                $containerCss
            </style>
        </head>
        <body>
            <div class="wrap">
                <iframe
                    id="player"
                    src="$embedSrc"
                    referrerpolicy="strict-origin-when-cross-origin"
                    allow="autoplay; encrypted-media; picture-in-picture"
                    frameborder="0">
                </iframe>
            </div>
            <script>
                var player = null;
                var playerReady = false;
                var pendingLoadId = null;
                var progressTimer = null;
                var tag = document.createElement('script');
                tag.src = "https://www.youtube.com/iframe_api";
                var firstScriptTag = document.getElementsByTagName('script')[0];
                firstScriptTag.parentNode.insertBefore(tag, firstScriptTag);

                function onYouTubeIframeAPIReady() {
                    player = new YT.Player('player', {
                        events: {
                            onReady: function(e) {
                                playerReady = true;
                                if (window.VizmoBridge) VizmoBridge.onPlayerReady();
                                if (pendingLoadId) {
                                    var nextId = pendingLoadId;
                                    pendingLoadId = null;
                                    try { e.target.loadVideoById({ videoId: nextId, startSeconds: 0 }); } catch (err) {}
                                    try { e.target.playVideo(); } catch (err) {}
                                } else if ($autoVal === 1) {
                                    e.target.playVideo();
                                }
                                startProgressLoop();
                            },
                            onStateChange: function(e) {
                                if (window.VizmoBridge) VizmoBridge.onStateChange(e.data);
                            },
                            onError: function(e) {
                                if (window.VizmoBridge) VizmoBridge.onError(e.data);
                            }
                        }
                    });
                }

                function startProgressLoop() {
                    if (progressTimer) clearInterval(progressTimer);
                    progressTimer = setInterval(function() {
                        if (player && typeof player.getCurrentTime === 'function') {
                            var cur = player.getCurrentTime() || 0;
                            var dur = player.getDuration() || 0;
                            if (window.VizmoBridge) VizmoBridge.onProgress(cur, dur);
                        }
                    }, 450);
                }

                window.vizmoPlay = function() { if (player && player.playVideo) player.playVideo(); };
                window.vizmoPause = function() { if (player && player.pauseVideo) player.pauseVideo(); };
                window.vizmoStop = function() {
                    pendingLoadId = null;
                    if (player && player.stopVideo) {
                        try { player.stopVideo(); } catch (e) {}
                    }
                };
                window.vizmoSeek = function(sec) { if (player && player.seekTo) player.seekTo(sec, true); };
                window.vizmoSetRate = function(rate) { if (player && player.setPlaybackRate) player.setPlaybackRate(rate); };
                window.vizmoLoad = function(id) {
                    if (!id) return;
                    if (player && playerReady && player.loadVideoById) {
                        pendingLoadId = null;
                        try { player.loadVideoById({ videoId: id, startSeconds: 0 }); } catch (e) { player.loadVideoById(id); }
                        try { if (player.playVideo) player.playVideo(); } catch (e) {}
                    } else {
                        pendingLoadId = id;
                    }
                };
                window.vizmoShutdown = function() {
                    if (progressTimer) {
                        clearInterval(progressTimer);
                        progressTimer = null;
                    }
                    if (player) {
                        try { if (player.stopVideo) player.stopVideo(); } catch (e) {}
                        try { if (player.destroy) player.destroy(); } catch (e) {}
                        player = null;
                    }
                };
            </script>
        </body>
        </html>
    """.trimIndent()
}
