package com.wifi.openmap.feature.three

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.os.Handler
import android.os.Looper
import android.webkit.JavascriptInterface
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.wifi.openmap.BuildConfig
import com.wifi.openmap.core.GeoPoint
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.ByteArrayInputStream
import java.io.File
import okhttp3.Cache
import java.util.concurrent.TimeUnit

/**
 * 3D 模式：WebView + CesiumJS，串流地政總署「可視化三維地圖」3D Tiles。
 *
 * 因為 data.map.gov.hk 冇回傳 Access-Control-Allow-Origin，
 * 這裡用 shouldInterceptRequest 代抓並補上 CORS 標頭。
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun ThreeDScreen(
    center: GeoPoint,
    title: String,
    onBack: () -> Unit,
    onPick: (GeoPoint) -> Unit,
) {
    val context = LocalContext.current
    val main = remember { Handler(Looper.getMainLooper()) }
    var webView by remember { mutableStateOf<WebView?>(null) }
    var ready by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("正在載入三維引擎…") }
    var tilesOn by remember { mutableStateOf(false) }

    val client = remember {
        OkHttpClient.Builder()
            .cache(Cache(File(context.cacheDir, "hk_3d_http"), 300L * 1024 * 1024))
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .build()
    }

    // Cesium 需要同源（http://127.0.0.1）才能建立 Web Worker，file:// 會被攔。
    val server = remember { LocalAssetServer(context).also { it.start() } }
    DisposableEffect(Unit) { onDispose { server.stop() } }

    BackHandler { onBack() }

    Box(Modifier.fillMaxSize()) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                WebView(ctx).apply {
                    setBackgroundColor(android.graphics.Color.BLACK)
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    settings.allowFileAccess = true
                    settings.mediaPlaybackRequiresUserGesture = false
                    settings.setSupportZoom(false)
                    settings.builtInZoomControls = false
                    webViewClient = ProxyClient(client)
                    addJavascriptInterface(
                        Bridge(
                            readyCallback = { main.post { ready = true; status = "三維引擎已就緒" } },
                            statusCallback = { message: String -> main.post { status = message } },
                            pickCallback = { lat: Double, lng: Double ->
                                main.post { onPick(GeoPoint(lat, lng)) }
                            },
                        ),
                        "AndroidBridge",
                    )
                    val url = buildString {
                        append("http://127.0.0.1:").append(server.port)
                        append("/cesium_viewer.html")
                        append("?lat=").append(center.lat)
                        append("&lng=").append(center.lng)
                        if (BuildConfig.HK3D_API_KEY.isNotBlank()) {
                            append("&key=").append(BuildConfig.HK3D_API_KEY)
                        }
                    }
                    loadUrl(url)
                    webView = this
                }
            },
        )

        Surface(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            color = Color(0xCC0D1A26),
            shape = RoundedCornerShape(16.dp),
        ) {
            Row(
                Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(onClick = onBack) { Text("返回", color = Color.White) }
                Text(
                    text = title,
                    modifier = Modifier.weight(1f),
                    color = Color.White,
                    style = MaterialTheme.typography.titleSmall,
                )
            }
        }

        if (!ready) {
            Column(
                modifier = Modifier.align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                CircularProgressIndicator(color = Color.White)
                Text(status, color = Color.White, style = MaterialTheme.typography.bodySmall)
            }
        }

        FloatingActionButton(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
                .size(64.dp),
            onClick = {
                tilesOn = !tilesOn
                webView?.evaluateJavascript("loadTiles($tilesOn)", null)
            },
        ) {
            Text(if (tilesOn) "關閉\n模型" else "三維\n模型", fontSize = 11.sp)
        }

        Surface(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = 12.dp, bottom = 16.dp, end = 96.dp),
            color = Color(0x99000000),
            shape = RoundedCornerShape(8.dp),
        ) {
            Text(
                text = "$status · © 地政總署",
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                color = Color.White,
                fontSize = 10.sp,
                maxLines = 2,
            )
        }
    }
}

private class Bridge(
    private val readyCallback: () -> Unit,
    private val statusCallback: (String) -> Unit,
    private val pickCallback: (Double, Double) -> Unit,
) {
    @JavascriptInterface
    fun onReady() = readyCallback()

    @JavascriptInterface
    fun onStatus(message: String) = statusCallback(message)

    @JavascriptInterface
    fun onPick(lat: Double, lng: Double) = pickCallback(lat, lng)
}

private class ProxyClient(private val client: OkHttpClient) : WebViewClient() {

    override fun shouldInterceptRequest(
        view: WebView,
        request: WebResourceRequest,
    ): WebResourceResponse? {
        val url = request.url.toString()
        if (!url.startsWith("https://data.map.gov.hk/")) return null
        return try {
            client.newCall(Request.Builder().url(url).build()).execute().use { response ->
                val bytes = response.body?.bytes() ?: return null
                val mime = when {
                    url.endsWith(".json") -> "application/json"
                    url.endsWith(".b3dm") -> "application/octet-stream"
                    url.endsWith(".glb") -> "model/gltf-binary"
                    url.endsWith(".png") -> "image/png"
                    url.endsWith(".jpg") -> "image/jpeg"
                    else -> "application/octet-stream"
                }
                WebResourceResponse(
                    mime,
                    null,
                    response.code,
                    "OK",
                    mapOf(
                        "Access-Control-Allow-Origin" to "*",
                        "Cache-Control" to "max-age=600",
                    ),
                    ByteArrayInputStream(bytes),
                )
            }
        } catch (e: Exception) {
            null
        }
    }

    override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
        super.onPageStarted(view, url, favicon)
    }
}