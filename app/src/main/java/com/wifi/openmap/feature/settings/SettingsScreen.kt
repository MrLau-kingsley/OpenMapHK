package com.wifi.openmap.feature.settings

import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wifi.openmap.BuildConfig
import com.wifi.openmap.core.Settings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/**
 * 設定／關於頁：資料語言、快取管理、資料來源與授權聲明。
 */
@Composable
fun SettingsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val settings = remember { Settings(context) }
    var language by remember { mutableStateOf(settings.language) }
    var cacheSize by remember { mutableStateOf(cacheSizeKb(context)) }
    val scope = rememberCoroutineScope()

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .statusBarsPadding()
            .padding(horizontal = 20.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onBack) { Text("返回") }
            Text(
                "設定",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
            )
        }

        SectionTitle("地點資料語言")
        listOf("zh" to "繁體中文", "en" to "English").forEach { (code, label) ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .clickable {
                        language = code
                        settings.language = code
                    }
                    .padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RadioButton(selected = language == code, onClick = {
                    language = code
                    settings.language = code
                })
                Text(label, style = MaterialTheme.typography.bodyLarge)
            }
        }
        Hint("只影響地點名稱／地址等資料語言，地圖介面維持繁體中文。")

        HorizontalDivider(Modifier.padding(vertical = 12.dp))

        SectionTitle("快取")
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text("圖磚與 API 回應快取", style = MaterialTheme.typography.bodyLarge)
                Text(
                    "目前約 ${"%.1f".format(cacheSize / 1024f)} MB",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            TextButton(onClick = {
                scope.launch {
                    withContext(Dispatchers.IO) { clearCaches(context) }
                    cacheSize = cacheSizeKb(context)
                    Toast.makeText(context, "已清除快取", Toast.LENGTH_SHORT).show()
                }
            }) { Text("清除") }
        }

        HorizontalDivider(Modifier.padding(vertical = 12.dp))

        SectionTitle("三維模型")
        Text(
            if (BuildConfig.HK3D_API_KEY.isBlank()) {
                "未設定 3D API Key。現時可瀏覽地政總署開放的 3D Tiles 模型；" +
                    "如需 3D 空間數據 API、室內地圖、街景 360，請向 3dmap@landsd.gov.hk 申請免費 Key，" +
                    "再於 local.properties 加入 HK3D_API_KEY。"
            } else {
                "已設定 3D API Key（${BuildConfig.HK3D_API_KEY.take(4)}…）。"
            },
            style = MaterialTheme.typography.bodyMedium,
        )

        HorizontalDivider(Modifier.padding(vertical = 12.dp))

        SectionTitle("資料來源與授權")
        Bullet("地圖圖磚、地名標籤、地點搜尋、點選識別、附近設施：地政總署 Map API（map.gov.hk / mapapi.hkmapservice.gov.hk）")
        Bullet("三維建築模型 3D Tiles：地政總署 3D Visualisation Map（data.map.gov.hk）")
        Bullet("三維行人路網路線：地政總署 Pedestrian Routing Network")
        Bullet("座標轉換：地政總署 geodetic.gov.hk（WGS84 ↔ HK80）")
        Bullet("以上資料依「資料一線通 data.gov.hk」開放數據條款使用，須註明來源")
        Hint("本程式為第三方應用，並非政府官方產品。")

        Spacer(Modifier.height(24.dp))
        Surface(
            Modifier.fillMaxWidth(),
            color = MaterialTheme.colorScheme.surfaceVariant,
        ) {
            Column(Modifier.padding(12.dp)) {
                Text("版本 ${BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.bodySmall)
                Text(
                    "CesiumJS ${com.wifi.openmap.core.CESIUM_VERSION}",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
        Spacer(Modifier.height(28.dp))
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text,
        modifier = Modifier.padding(top = 12.dp, bottom = 6.dp),
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.SemiBold,
    )
}

@Composable
private fun Hint(text: String) {
    Text(
        text,
        modifier = Modifier.padding(top = 4.dp, bottom = 8.dp),
        style = MaterialTheme.typography.bodySmall,
        fontSize = 12.sp,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun Bullet(text: String) {
    Text(
        "・$text",
        modifier = Modifier.padding(vertical = 3.dp),
        style = MaterialTheme.typography.bodySmall,
    )
}

private fun cacheSizeKb(context: android.content.Context): Long {
    fun sizeOf(dir: File?): Long {
        if (dir == null || !dir.exists()) return 0
        return dir.walkBottomUp().filter { it.isFile }.sumOf { it.length() }
    }
    return sizeOf(File(context.cacheDir, "hk_openmap_http")) / 1024 +
        sizeOf(File(context.cacheDir, "hk_3d_http")) / 1024
}

private fun clearCaches(context: android.content.Context) {
    listOf("hk_openmap_http", "hk_3d_http").forEach { name ->
        File(context.cacheDir, name).deleteRecursively()
    }
}