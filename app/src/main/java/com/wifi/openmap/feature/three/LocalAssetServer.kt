package com.wifi.openmap.feature.three

import android.content.Context
import java.io.BufferedOutputStream
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.Executors

/**
 * 極簡本機靜態伺服器：把 assets/web 以 http://127.0.0.1:port 提供。
 *
 * 為什麼需要它：Cesium 的 Worker、3D Tiles 解析都靠 Web Worker，
 * 而 Chromium 會拒絕 file:// 頁面載入跨來源 Worker（"Refused to cross-origin
 * redirects of the top-level worker script"），地球圖磚因此永遠建不出來。
 * 換成 http://127.0.0.1 之後，同源 Worker、fetch、CORS 全部正常。
 */
class LocalAssetServer(
    private val context: Context,
    private val root: String = "web",
) {

    @Volatile
    var port: Int = 0
        private set

    private var serverSocket: ServerSocket? = null
    private val pool = Executors.newFixedThreadPool(6)

    fun start(): Int {
        serverSocket?.let { return port }
        val socket = ServerSocket(0, 50, InetAddress.getByName("127.0.0.1"))
        port = socket.localPort
        serverSocket = socket
        Thread {
            while (!socket.isClosed) {
                val client = try {
                    socket.accept()
                } catch (e: Exception) {
                    break
                }
                pool.execute { serve(client) }
            }
        }.apply {
            isDaemon = true
            name = "asset-server"
        }.start()
        return port
    }

    fun stop() {
        runCatching { serverSocket?.close() }
        serverSocket = null
        pool.shutdownNow()
    }

    private fun serve(socket: Socket) {
        socket.use { client ->
            client.soTimeout = 10_000
            val reader = client.getInputStream().bufferedReader()
            val requestLine = reader.readLine() ?: return
            // 讀掉 header，避免連線殘留
            while (true) {
                val line = reader.readLine() ?: break
                if (line.isEmpty()) break
            }
            val path = requestLine.split(" ").getOrNull(1)
                ?.substringBefore('?')
                ?.trimStart('/')
                ?.takeIf { it.isNotEmpty() }
                ?: "cesium_viewer.html"

            val out = BufferedOutputStream(client.getOutputStream())
            val bytes = runCatching { context.assets.open("$root/$path").use { it.readBytes() } }.getOrNull()
            if (bytes == null) {
                val body = "404 Not Found".toByteArray()
                out.write(
                    (
                        "HTTP/1.1 404 Not Found\r\n" +
                            "Content-Type: text/plain; charset=utf-8\r\n" +
                            "Content-Length: ${body.size}\r\n" +
                            "Connection: close\r\n\r\n"
                        ).toByteArray()
                )
                out.write(body)
            } else {
                out.write(
                    (
                        "HTTP/1.1 200 OK\r\n" +
                            "Content-Type: ${mimeOf(path)}\r\n" +
                            "Content-Length: ${bytes.size}\r\n" +
                            "Cache-Control: max-age=3600\r\n" +
                            "Access-Control-Allow-Origin: *\r\n" +
                            "Connection: close\r\n\r\n"
                        ).toByteArray()
                )
                out.write(bytes)
            }
            out.flush()
        }
    }

    private fun mimeOf(path: String): String = when (path.substringAfterLast('.', "").lowercase()) {
        "html", "htm" -> "text/html; charset=utf-8"
        "js", "mjs" -> "application/javascript; charset=utf-8"
        "css" -> "text/css; charset=utf-8"
        "json", "geojson" -> "application/json; charset=utf-8"
        "png" -> "image/png"
        "jpg", "jpeg" -> "image/jpeg"
        "gif" -> "image/gif"
        "svg" -> "image/svg+xml"
        "wasm" -> "application/wasm"
        "glb" -> "model/gltf-binary"
        "gltf" -> "model/gltf+json"
        "ktx2" -> "image/ktx2"
        "b3dm", "pnts", "i3dm", "cmpt" -> "application/octet-stream"
        "woff" -> "font/woff"
        "woff2" -> "font/woff2"
        "ttf" -> "font/ttf"
        else -> "application/octet-stream"
    }
}