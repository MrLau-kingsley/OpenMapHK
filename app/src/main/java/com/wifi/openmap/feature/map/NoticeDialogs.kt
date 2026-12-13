package com.wifi.openmap.feature.map

import android.content.Intent
import android.net.Uri
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext

enum class NoticeKind { STREET_VIEW, INDOOR }

@Composable
fun NoticeDialog(kind: NoticeKind, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val (title, message) = when (kind) {
        NoticeKind.STREET_VIEW -> "街景 360" to
            "街景 360 由地政總署的 Streetscape 360 API 提供，需要 API key 及官方 JavaScript SDK 才能串流全景圖。\n\n" +
            "未設定 key 時，可先在 Open3Dhk 平台瀏覽同一套全景影像。"
        NoticeKind.INDOOR -> "三維室內地圖" to
            "三維室內地圖（港鐵站及指定建築）同樣需要地政總署 3D API key。\n\n" +
            "取得 key 後，可在這裡接入樓層平面、出口與室內 POI；現時可先到 Open3Dhk 查看。"
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(message) },
        confirmButton = {
            TextButton(onClick = {
                runCatching {
                    context.startActivity(
                        Intent(Intent.ACTION_VIEW, Uri.parse("https://3d.map.gov.hk/?l=zh-HK"))
                    )
                }
                onDismiss()
            }) { Text("開啟 Open3Dhk") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("關閉") }
        },
    )
}