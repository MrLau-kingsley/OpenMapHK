package com.wifi.openmap.feature.map

import android.Manifest
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wifi.openmap.core.GeoMath
import com.wifi.openmap.core.GeoPoint
import com.wifi.openmap.core.HkApi
import com.wifi.openmap.core.LocalHk80Frame
import com.wifi.openmap.core.LocationHelper
import com.wifi.openmap.core.NearbyItem
import com.wifi.openmap.core.Place
import com.wifi.openmap.core.PlaceDetail
import com.wifi.openmap.core.RoutePlan
import com.wifi.openmap.core.Settings
import com.wifi.openmap.feature.place.PlaceSheetContent
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.Style
import kotlin.math.max

private val DEFAULT_CENTER = GeoPoint(22.3193, 114.1694)
private const val DEFAULT_ZOOM = 12.5

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun MapScreen(
    pendingPoint: GeoPoint? = null,
    onPendingPointHandled: () -> Unit = {},
    onOpen3D: (GeoPoint, String) -> Unit,
    onOpenSettings: () -> Unit = {},
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val api = remember { HkApi(context) }
    val settings = remember { Settings(context) }
    val location = remember { LocationHelper(context) }

    var map by remember { mutableStateOf<MapLibreMap?>(null) }
    var style by remember { mutableStateOf<Style?>(null) }
    var center by remember { mutableStateOf(DEFAULT_CENTER) }
    var zoom by remember { mutableDoubleStateOf(DEFAULT_ZOOM) }

    var basemap by remember { mutableStateOf(settings.basemap) }
    var labels by remember { mutableStateOf(settings.labelsVisible) }
    var showLayers by remember { mutableStateOf(false) }

    var query by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<Place>>(emptyList()) }
    var pickedName by remember { mutableStateOf("") }
    var searching by remember { mutableStateOf(false) }
    var searchError by remember { mutableStateOf<String?>(null) }

    var sheetOpen by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(false) }
    var point by remember { mutableStateOf<GeoPoint?>(null) }
    var detail by remember { mutableStateOf<PlaceDetail?>(null) }
    var nearby by remember { mutableStateOf<List<NearbyItem>>(emptyList()) }
    var route by remember { mutableStateOf<RoutePlan?>(null) }
    var routeLoading by remember { mutableStateOf(false) }
    var showSteps by remember { mutableStateOf(false) }
    var frame by remember { mutableStateOf<LocalHk80Frame?>(null) }
    var myLocation by remember { mutableStateOf<GeoPoint?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    var notice by remember { mutableStateOf<NoticeKind?>(null) }

    val styleJson = remember { MapStyles.build(settings.basemap, settings.labelsVisible) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    fun toast(text: String) {
        message = text
    }

    fun applyBasemap(target: Style?) {
        target ?: return
        target.setVisibility(MapStyles.ID_TOPO, basemap != "imagery")
        target.setVisibility(MapStyles.ID_IMAGERY, basemap == "imagery")
        target.setVisibility(MapStyles.ID_LABEL, labels)
    }

    fun openPoint(target: GeoPoint) {
        point = target
        sheetOpen = true
        loading = true
        detail = null
        nearby = emptyList()
        route = null
        style?.setPoint("pins", target)
        map?.moveTo(target, max(zoom, 17.0))
        scope.launch {
            val hk = api.wgsToHk80(target)
            if (hk == null) {
                toast("無法轉換座標，請檢查網絡")
                loading = false
                return@launch
            }
            detail = api.identify(hk, settings.language)
            nearby = api.nearby(hk, settings.language)
                .map { item ->
                    val approx = frame?.toWgs84(item.hk80) ?: target
                    item.copy(
                        latLng = approx,
                        distanceMeters = GeoMath.distanceMeters(target, approx),
                    )
                }
                .sortedBy { it.distanceMeters }
            loading = false
        }
    }

    fun selectPlace(place: Place) {
        val name = place.displayName.ifBlank { place.displayAddress }
        pickedName = name
        query = name
        results = emptyList()
        scope.launch {
            val target = api.hk80ToWgs(place.hk80) ?: frame?.toWgs84(place.hk80)
            if (target == null) toast("無法定位此搜尋結果") else openPoint(target)
        }
    }

    fun planRoute() {
        val destination = point ?: return
        val start = myLocation ?: location.lastKnown()
        if (start == null) {
            toast(if (location.hasPermission()) "尚未取得你嘅位置，請稍後再試" else "請先按「定位」允許定位，再規劃步行路線")
            return
        }
        routeLoading = true
        scope.launch {
            val plan = api.pedestrianRoute(start, destination, settings.language)
            if (plan == null || plan.points.isEmpty()) {
                toast("未能取得步行路線，此位置可能不在三維行人路網覆蓋範圍")
            } else {
                route = plan
                style?.setLine("route", plan.points)
                map?.fitPoints(plan.points)
                sheetOpen = false
            }
            routeLoading = false
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { granted ->
        if (granted.values.any { it }) {
            scope.launch {
                val current = location.current()
                if (current == null) {
                    toast("未能取得目前位置")
                } else {
                    myLocation = current
                    style?.setPoint("me", current)
                    openPoint(current)
                }
            }
        } else {
            toast("需要定位權限才能顯示你嘅位置")
        }
    }

    fun locate() {
        if (location.hasPermission()) {
            scope.launch {
                val current = location.current() ?: location.lastKnown()
                if (current == null) {
                    toast("未能取得目前位置")
                } else {
                    myLocation = current
                    style?.setPoint("me", current)
                    openPoint(current)
                }
            }
        } else {
            permissionLauncher.launch(
                arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
            )
        }
    }

    LaunchedEffect(Unit) {
        val hk = api.wgsToHk80(DEFAULT_CENTER)
        if (hk != null) frame = LocalHk80Frame(DEFAULT_CENTER, hk)
        if (location.hasPermission()) {
            myLocation = location.lastKnown()
            myLocation?.let { style?.setPoint("me", it) }
        }
    }

    LaunchedEffect(query) {
        val text = query.trim()
        if (text.isEmpty() || text == pickedName) {
            results = emptyList()
            searching = false
            searchError = null
            return@LaunchedEffect
        }
        delay(320)
        searching = true
        val outcome = runCatching { api.search(text) }
        searching = false
        outcome.onSuccess {
            results = it
            searchError = null
        }.onFailure {
            results = emptyList()
            searchError = it.message ?: it.javaClass.simpleName
        }
    }

    LaunchedEffect(pendingPoint) {
        val target = pendingPoint ?: return@LaunchedEffect
        openPoint(target)
        onPendingPointHandled()
    }

    LaunchedEffect(basemap, labels) {
        settings.basemap = basemap
        settings.labelsVisible = labels
        applyBasemap(style)
    }

    LaunchedEffect(message) {
        message?.let {
            Toast.makeText(context, it, Toast.LENGTH_SHORT).show()
            message = null
        }
    }

    Box(Modifier.fillMaxSize()) {
        MapCanvas(
            modifier = Modifier.fillMaxSize(),
            styleJson = styleJson,
            onMapReady = { mapRef, styleRef ->
                map = mapRef
                style = styleRef
                applyBasemap(styleRef)
                mapRef.moveTo(center, zoom)
                myLocation?.let { styleRef.setPoint("me", it) }
                point?.let { styleRef.setPoint("pins", it) }
            },
            onTap = { openPoint(it) },
            onCameraIdle = { target, currentZoom ->
                center = target
                zoom = currentZoom
            },
        )

        // ------------------------------------------------------ 搜尋
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 16.dp)
                .padding(top = 8.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(26.dp),
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 6.dp,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedTextField(
                        value = query,
                        onValueChange = {
                            query = it
                            pickedName = ""
                        },
                        modifier = Modifier.weight(1f),
                        placeholder = { Text("搜尋地點、地址或設施") },
                        singleLine = true,
                        shape = RoundedCornerShape(24.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Color.Transparent,
                            unfocusedBorderColor = Color.Transparent,
                        ),
                    )
                    if (query.isNotEmpty()) {
                        TextButton(onClick = {
                            query = ""
                            pickedName = ""
                            results = emptyList()
                        }) { Text("清除") }
                    }
                }
            }

            val trimmed = query.trim()
            val showPanel = searching ||
                searchError != null ||
                results.isNotEmpty() ||
                (trimmed.length >= 2 && trimmed != pickedName)

            if (showPanel) {
                Spacer(Modifier.height(8.dp))
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    shadowElevation = 8.dp,
                ) {
                    when {
                        searching -> Row(
                            Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            CircularProgressIndicator(Modifier.padding(end = 12.dp).height(18.dp))
                            Text("搜尋中…", style = MaterialTheme.typography.bodyMedium)
                        }

                        searchError != null -> Column(
                            Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                        ) {
                            Text(
                                "搜尋失敗：$searchError",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.error,
                            )
                            TextButton(onClick = {
                                val keep = query
                                query = ""
                                scope.launch {
                                    kotlinx.coroutines.delay(50)
                                    query = keep
                                }
                            }) { Text("重試") }
                        }

                        results.isEmpty() -> Column(
                            Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                        ) {
                            Text(
                                "搵唔到「$trimmed」",
                                style = MaterialTheme.typography.bodyMedium,
                            )
                            Text(
                                "試下輸入地址、屋苑或設施名稱",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }

                        else -> LazyColumn(Modifier.heightIn(max = 300.dp)) {
                            items(results) { place ->
                                Column(
                                    Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 10.dp),
                                ) {
                                    Text(
                                        place.displayName.ifBlank { place.displayAddress },
                                        style = MaterialTheme.typography.bodyLarge,
                                    )
                                    Text(
                                        listOf(place.displayAddress, place.districtZh)
                                            .filter { it.isNotBlank() }
                                            .joinToString(" · "),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Spacer(Modifier.height(6.dp))
                                    TextButton(onClick = { selectPlace(place) }) { Text("前往") }
                                }
                                HorizontalDivider()
                            }
                        }
                    }
                }
            }
        }

        // ------------------------------------------------------ 右側按鈕
        Column(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 16.dp, bottom = 140.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.End,
        ) {
            FloatingActionButton(
                modifier = Modifier.size(56.dp),
                onClick = {
                    basemap = if (basemap == "imagery") "topo" else "imagery"
                },
            ) { Text(if (basemap == "imagery") "地圖" else "影像", fontSize = 11.sp) }

            FloatingActionButton(
                modifier = Modifier.size(56.dp),
                onClick = { showLayers = true },
            ) {
                Text("圖層", fontSize = 11.sp)
            }

            FloatingActionButton(
                modifier = Modifier.size(56.dp),
                onClick = {
                    val target = point ?: center
                    onOpen3D(target, detail?.title ?: "3D 香港")
                },
            ) { Text("3D", fontSize = 13.sp, fontWeight = FontWeight.Bold) }

            FloatingActionButton(
                modifier = Modifier.size(56.dp),
                onClick = { locate() },
            ) {
                Text("定位", fontSize = 11.sp)
            }
        }

        // ------------------------------------------------------ 版權
        Surface(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(10.dp),
            color = Color(0xCCFFFFFF),
            shape = RoundedCornerShape(6.dp),
        ) {
            Text(
                "© 地政總署 Lands Department｜開放數據",
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                fontSize = 10.sp,
                color = Color(0xFF333333),
            )
        }

        // ------------------------------------------------------ 路線卡
        route?.let { plan ->
            Surface(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 96.dp),
                shape = RoundedCornerShape(18.dp),
                shadowElevation = 8.dp,
            ) {
                Row(
                    Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(
                        Modifier
                            .weight(1f)
                            .clickable(enabled = plan.steps.isNotEmpty()) { showSteps = true },
                    ) {
                        Text(
                            "步行 ${GeoMath.formatDistance(plan.distanceMeters)} · ${GeoMath.formatDuration(plan.durationSeconds)}",
                            style = MaterialTheme.typography.titleSmall,
                        )
                        Text(
                            if (plan.steps.isEmpty()) {
                                "三維行人路網"
                            } else {
                                "共 ${plan.steps.size} 段指示 · 點擊查看"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    TextButton(onClick = {
                        route = null
                        style?.setLine("route", emptyList())
                    }) { Text("清除") }
                }
            }
        }

        if (routeLoading) {
            CircularProgressIndicator(
                Modifier
                    .align(Alignment.Center)
                    .padding(24.dp)
            )
        }
    }

    if (sheetOpen) {
        ModalBottomSheet(
            onDismissRequest = { sheetOpen = false },
            sheetState = sheetState,
        ) {
            PlaceSheetContent(
                title = detail?.title?.ifBlank { pointLabel(loading) } ?: pointLabel(loading),
                subtitle = detail?.subtitle.orEmpty(),
                point = point,
                detail = detail,
                nearby = nearby,
                loading = loading,
                onOpen3D = {
                    point?.let { onOpen3D(it, detail?.title ?: "3D 香港") }
                },
                onRoute = { planRoute() },
                onStreetView = { notice = NoticeKind.STREET_VIEW },
                onIndoor = { notice = NoticeKind.INDOOR },
                onNearbyClick = { item ->
                    item.latLng?.let { target ->
                        sheetOpen = false
                        style?.setPoint("pins", target)
                        map?.moveTo(target, 18.0)
                        point = target
                    }
                },
            )
        }
    }

    if (showLayers) {
        AlertDialog(
            onDismissRequest = { showLayers = false },
            confirmButton = {
                TextButton(onClick = { showLayers = false }) { Text("完成") }
            },
            title = { Text("圖層") },
            text = {
                Column {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = basemap != "imagery",
                            onClick = { basemap = "topo" },
                            label = { Text("地形圖") },
                        )
                        FilterChip(
                            selected = basemap == "imagery",
                            onClick = { basemap = "imagery" },
                            label = { Text("航拍圖") },
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    FilterChip(
                        selected = labels,
                        onClick = { labels = !labels },
                        label = { Text("地名標籤") },
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "圖資：地政總署 Map API（向量／圖磚服務）",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    HorizontalDivider(Modifier.padding(top = 12.dp))
                    TextButton(
                        onClick = {
                            showLayers = false
                            onOpenSettings()
                        },
                    ) { Text("設定、快取與資料來源") }
                }
            },
        )
    }

    notice?.let { kind ->
        NoticeDialog(kind = kind, onDismiss = { notice = null })
    }

    if (showSteps) {
        AlertDialog(
            onDismissRequest = { showSteps = false },
            confirmButton = {
                TextButton(onClick = { showSteps = false }) { Text("關閉") }
            },
            title = { Text("步行指示") },
            text = {
                LazyColumn(Modifier.heightIn(max = 420.dp)) {
                    items(route?.steps.orEmpty()) { step ->
                        Text(
                            step,
                            modifier = Modifier.padding(vertical = 6.dp),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        HorizontalDivider()
                    }
                }
            },
        )
    }
}

private fun pointLabel(loading: Boolean): String = if (loading) "讀取中…" else "選取的位置"