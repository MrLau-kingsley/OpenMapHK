package com.wifi.openmap.feature.place

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AssistChip
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.wifi.openmap.core.GeoMath
import com.wifi.openmap.core.GeoPoint
import com.wifi.openmap.core.NearbyItem
import com.wifi.openmap.core.PlaceDetail

@Composable
fun PlaceSheetContent(
    title: String,
    subtitle: String,
    point: GeoPoint?,
    detail: PlaceDetail?,
    nearby: List<NearbyItem>,
    loading: Boolean,
    onOpen3D: () -> Unit,
    onRoute: () -> Unit,
    onStreetView: () -> Unit,
    onIndoor: () -> Unit,
    onNearbyClick: (NearbyItem) -> Unit,
) {
    var tab by remember { mutableIntStateOf(0) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .padding(bottom = 28.dp),
    ) {
        Text(text = title, style = MaterialTheme.typography.titleLarge)
        if (subtitle.isNotBlank()) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AssistChip(onClick = onOpen3D, label = { Text("3D 檢視") })
            AssistChip(onClick = onRoute, label = { Text("步行路線") })
            AssistChip(onClick = onStreetView, label = { Text("街景 360") })
            AssistChip(onClick = onIndoor, label = { Text("室內地圖") })
        }

        Spacer(Modifier.height(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = tab == 0,
                onClick = { tab = 0 },
                label = { Text("概覽") },
            )
            FilterChip(
                selected = tab == 1,
                onClick = { tab = 1 },
                label = { Text("附近 (${nearby.size})") },
            )
        }
        Spacer(Modifier.height(12.dp))

        when (tab) {
            0 -> OverviewTab(detail = detail, point = point, loading = loading)
            else -> NearbyTab(items = nearby, loading = loading, onClick = onNearbyClick)
        }
    }
}

@Composable
private fun OverviewTab(detail: PlaceDetail?, point: GeoPoint?, loading: Boolean) {
    if (loading) {
        Column(Modifier.fillMaxWidth().heightIn(min = 160.dp)) {
            CircularProgressIndicator(Modifier.padding(24.dp))
            Text("正在讀取地點資料…", style = MaterialTheme.typography.bodyMedium)
        }
        return
    }
    if (detail == null) {
        Text("此位置沒有詳細資料", style = MaterialTheme.typography.bodyMedium)
        return
    }

    val groups = detail.blocks.flatMap { it.facilities }.groupBy { it.category }
    Column(
        Modifier
            .heightIn(max = 380.dp)
            .verticalScroll(rememberScrollState()),
    ) {
        point?.let {
            Text(
                text = "座標 ${"%.6f".format(it.lat)}, ${"%.6f".format(it.lng)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(8.dp))
        }

        if (detail.lots.isNotEmpty()) {
            Text("地段", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(4.dp))
            detail.lots.forEach {
                Text(it, style = MaterialTheme.typography.bodySmall)
            }
            Spacer(Modifier.height(12.dp))
        }

        if (groups.isEmpty()) {
            Text(
                "此位置未有設施記錄，可在「附近」查看周邊設施。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        groups.forEach { (category, items) ->
            Spacer(Modifier.height(10.dp))
            Text(
                text = category,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(Modifier.height(4.dp))
            items.take(12).forEach { facility ->
                Column(Modifier.padding(vertical = 4.dp)) {
                    Text(facility.name, style = MaterialTheme.typography.bodyMedium)
                    if (facility.address.isNotBlank()) {
                        Text(
                            facility.address,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    facility.details.take(4).forEach { (key, value) ->
                        Text(
                            "$key：$value",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            if (items.size > 12) {
                Text(
                    "另有 ${items.size - 12} 項…",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            HorizontalDivider(Modifier.padding(top = 6.dp))
        }
    }
}

@Composable
private fun NearbyTab(items: List<NearbyItem>, loading: Boolean, onClick: (NearbyItem) -> Unit) {
    if (loading) {
        CircularProgressIndicator(Modifier.padding(24.dp))
        return
    }
    if (items.isEmpty()) {
        Text("附近未找到設施記錄", style = MaterialTheme.typography.bodyMedium)
        return
    }
    LazyColumn(Modifier.heightIn(max = 380.dp)) {
        items(items) { item ->
            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
            ) {
                Text(item.name.ifBlank { item.address }, style = MaterialTheme.typography.bodyLarge)
                if (item.address.isNotBlank()) {
                    Text(
                        item.address,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (item.distanceMeters > 0) {
                        Text(
                            GeoMath.formatDistance(item.distanceMeters),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    if (item.category.isNotBlank()) {
                        Text(
                            item.category,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Spacer(Modifier.height(4.dp))
                AssistChip(onClick = { onClick(item) }, label = { Text("在地圖上查看") })
            }
            HorizontalDivider()
        }
    }
}