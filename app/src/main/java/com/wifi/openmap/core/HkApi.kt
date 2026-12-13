package com.wifi.openmap.core

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Cache
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

/**
 * 地政總署 Map API 的輕量客戶端。
 *
 * 全部請求都經 OkHttp 快取 + 手動 debounce（由 UI 層控制），避免觸犯公平使用條款。
 * 純解析邏輯放喺檔案底部的 top-level 函式，方便單元測試。
 */
class HkApi(context: Context) {

    private val client: OkHttpClient = OkHttpClient.Builder()
        .cache(Cache(File(context.cacheDir, "hk_openmap_http"), 80L * 1024 * 1024))
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .addInterceptor { chain ->
            val response = chain.proceed(chain.request())
            if (!response.isSuccessful) {
                android.util.Log.w("HkApi", "${chain.request().url} -> ${response.code}")
            }
            response
        }
        .build()

    private val detailCache = object : LinkedHashMap<String, PlaceDetail>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, PlaceDetail>?): Boolean =
            size > 12
    }

    // ---------------------------------------------------------------- 搜尋

    suspend fun search(query: String, limit: Int = 20): List<Place> =
        searchChecked(query, limit).getOrDefault(emptyList())

    suspend fun searchChecked(query: String, limit: Int = 20): Result<List<Place>> {
        if (query.isBlank()) return Result.success(emptyList())
        val url = "$BASE_MAP/gs/api/v1.0.0/locationSearch?q=${encode(query)}"
        val body = getJson(url) ?: return Result.failure(IOException("搜尋服務連線失敗"))
        return runCatching { parseSearch(body, limit) }
    }

    // ---------------------------------------------------------- 地點詳情

    suspend fun identify(hk80: Hk80Point, lang: String): PlaceDetail? {
        val key = "%.1f,%.1f,$lang".format(hk80.e, hk80.n)
        detailCache[key]?.let { return it }
        val url = "$BASE_MAP/gs/api/v1.0.0/identify?x=${hk80.e}&y=${hk80.n}&lang=$lang"
        val body = getJson(url) ?: return null
        val detail = runCatching { parseIdentify(body) }.getOrNull() ?: return null
        detailCache[key] = detail
        return detail
    }

    // ---------------------------------------------------------- 附近設施

    suspend fun nearby(hk80: Hk80Point, lang: String): List<NearbyItem> {
        val url = "$BASE_MAP/gs/api/v1.0.0/searchNearby?x=${hk80.e}&y=${hk80.n}&lang=$lang"
        val body = getJson(url) ?: return emptyList()
        return runCatching { parseNearby(body) }.getOrDefault(emptyList())
    }

    // ---------------------------------------------------------- 座標轉換

    suspend fun wgsToHk80(point: GeoPoint): Hk80Point? {
        val url = "$BASE_GEODETIC/transform/v2/?inSys=wgsgeog&outSys=hkgrid" +
            "&lat=${point.lat}&long=${point.lng}"
        val body = getJson(url) ?: return null
        return runCatching {
            val json = JSONObject(body)
            val n = json.optDouble("hkN", Double.NaN)
            val e = json.optDouble("hkE", Double.NaN)
            if (n.isNaN() || e.isNaN()) null else Hk80Point(e, n)
        }.getOrNull()
    }

    suspend fun hk80ToWgs(hk80: Hk80Point): GeoPoint? {
        val url = "$BASE_GEODETIC/transform/v2/?inSys=hkgrid&outSys=wgsgeog" +
            "&e=${hk80.e}&n=${hk80.n}"
        val body = getJson(url) ?: return null
        return runCatching {
            val json = JSONObject(body)
            val lat = json.optDouble("wgsLat", Double.NaN)
            val lng = json.optDouble("wgsLong", Double.NaN)
            if (lat.isNaN() || lng.isNaN()) null else GeoPoint(lat, lng)
        }.getOrNull()
    }

    // ---------------------------------------------------------- 步行路線

    suspend fun pedestrianRoute(from: GeoPoint, to: GeoPoint, lang: String): RoutePlan? {
        val stops = JSONObject().apply {
            put(
                "features", JSONArray().apply {
                    put(stop("起點", from))
                    put(stop("終點", to))
                }
            )
        }.toString()
        val url = "$BASE_ROUTE/PedRoute/NAServer/route/solve" +
            "?stops=${encode(stops)}" +
            // directionsLanguage 要 "zh-HK" 才會出中文指示，"zh" 會退成英文
            "&travelMode=1&directionsLanguage=${if (lang.startsWith("zh")) "zh-HK" else "en"}" +
            "&outSR=4326&f=json&returnZ=true" +
            "&directionsLengthUnits=esriNAUMeters&directionStyleName=${encode("NA Campus")}"
        val body = getJson(url) ?: return null
        return runCatching { parsePedestrianRoute(body) }.getOrNull()
    }

    private fun stop(label: String, point: GeoPoint): JSONObject = JSONObject().apply {
        put("attributes", JSONObject().put("Name", label))
        put(
            "geometry", JSONObject().apply {
                put("spatialReference", JSONObject().put("latestWkid", 4326))
                put("x", point.lng)
                put("y", point.lat)
                put("z", 0)
            }
        )
    }

    // ---------------------------------------------------------------- 內部

    private suspend fun getJson(url: String): String? = withContext(Dispatchers.IO) {
        runCatching {
            val request = Request.Builder()
                .url(url)
                // 注意：切勿自行設定 User-Agent，政府 API 的 WAF 會對非白名單 UA 回 403。
                .build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) null else response.body?.string()
            }
        }.getOrNull()
    }

    private fun encode(value: String): String = URLEncoder.encode(value, "UTF-8")

    companion object {
        const val BASE_MAP = "https://www.map.gov.hk"
        const val BASE_GEODETIC = "https://www.geodetic.gov.hk"
        const val BASE_TILES = "https://mapapi.hkmapservice.gov.hk"
        const val BASE_ROUTE = "https://mapapi.hkmapservice.gov.hk"
        const val TILE_3D_TILESET = "https://data.map.gov.hk/api/3d-data/3dtiles/f2/tileset.json"
    }
}

// ============================================================ 純解析（可測試）

internal fun parseSearch(body: String, limit: Int = 20): List<Place> {
    val array = JSONArray(body)
    return buildList {
        for (i in 0 until minOf(array.length(), limit)) {
            val item = array.optJSONObject(i) ?: continue
            val hk80 = Hk80Point(item.optDouble("x"), item.optDouble("y"))
            if (hk80.e == 0.0 || hk80.n == 0.0) continue
            add(
                Place(
                    nameZh = text(item, "nameZH"),
                    nameEn = text(item, "nameEN"),
                    addressZh = text(item, "addressZH"),
                    addressEn = text(item, "addressEN"),
                    districtZh = text(item, "districtZH"),
                    hk80 = hk80,
                )
            )
        }
    }
}

internal fun parseIdentify(body: String): PlaceDetail {
    val root = JSONObject(body)
    val results = root.optJSONArray("results") ?: JSONArray()
    val blocks = mutableListOf<BuildingBlock>()
    val lots = mutableListOf<String>()
    var title = ""
    var subtitle = ""

    for (i in 0 until results.length()) {
        val group = results.optJSONObject(i) ?: continue
        when (group.optString("type")) {
            "ADDRESS" -> {
                val items = group.optJSONArray("addressInfo") ?: continue
                for (j in 0 until items.length()) {
                    val item = items.optJSONObject(j) ?: continue
                    val name = text(item, "cname").ifBlank { text(item, "ename") }
                    val address = text(item, "caddress").ifBlank { text(item, "eaddress") }
                    if (title.isBlank()) title = name.ifBlank { address }
                    if (subtitle.isBlank()) subtitle = address

                    val facilities = mutableListOf<FacilityItem>()
                    val groups = item.optJSONArray("facility")
                    if (groups != null) {
                        for (k in 0 until groups.length()) {
                            val facGroup = groups.optJSONObject(k) ?: continue
                            val category = text(facGroup, "cheader").ifBlank { text(facGroup, "eheader") }
                            val list = facGroup.optJSONArray("addressInfo") ?: continue
                            for (m in 0 until minOf(list.length(), 40)) {
                                val fac = list.optJSONObject(m) ?: continue
                                facilities += FacilityItem(
                                    category = category,
                                    name = text(fac, "cname").ifBlank { text(fac, "ename") },
                                    address = text(fac, "caddress").ifBlank { text(fac, "eaddress") },
                                    details = (fac.optJSONObject("cextrainfo") ?: fac.optJSONObject("eextrainfo"))
                                        ?.let { extras(it) } ?: emptyList(),
                                )
                            }
                        }
                    }
                    blocks += BuildingBlock(name = name, address = address, facilities = facilities)
                }
            }

            "LOT" -> {
                val items = group.optJSONArray("addressInfo") ?: continue
                for (j in 0 until items.length()) {
                    val item = items.optJSONObject(j) ?: continue
                    val lot = text(item, "LOT_FULLNAME").ifBlank { text(item, "LOTNAME") }
                    if (lot.isNotBlank()) lots += lot
                }
            }
        }
    }

    if (title.isBlank()) {
        title = lots.firstOrNull() ?: "此位置沒有詳細資料"
    }
    return PlaceDetail(title = title, subtitle = subtitle, blocks = blocks, lots = lots.distinct())
}

internal fun parseNearby(body: String, limit: Int = 60): List<NearbyItem> {
    val array = JSONArray(body)
    return buildList {
        for (i in 0 until minOf(array.length(), limit)) {
            val item = array.optJSONObject(i) ?: continue
            val e = item.optDouble("x")
            val n = item.optDouble("y")
            if (e == 0.0 || n == 0.0) continue
            val keys = item.optJSONArray("additionalInfoKey")
            val values = item.optJSONArray("additionalInfoValue")
            val category = if (keys != null && keys.length() > 0) {
                val key = clean(keys.optString(0))
                val value = clean(values?.optString(0).orEmpty())
                listOf(key, value).filter { it.isNotBlank() && it != "null" }.joinToString("：")
            } else ""
            add(
                NearbyItem(
                    name = clean(text(item, "name")),
                    address = clean(text(item, "address")),
                    category = category,
                    hk80 = Hk80Point(e, n),
                )
            )
        }
    }
}

/**
 * 解析三維行人路網 route/solve 回應。
 *
 * 回應結構要留意兩點：
 * 1. 距離／時間喺 `routes.features[0].attributes.Total_Length`（米）同 `Total_Time`（分鐘）；
 * 2. `directions` 係「陣列包住每個 route 嘅物件」，逐段指示喺 `directions[0].features[*].attributes.text`。
 */
internal fun parsePedestrianRoute(body: String): RoutePlan? {
    val root = JSONObject(body)
    val routes = root.optJSONObject("routes")?.optJSONArray("features")
    val feature = routes?.optJSONObject(0) ?: return null
    val attributes = feature.optJSONObject("attributes") ?: JSONObject()

    val directions = root.optJSONArray("directions")
    val routeBlock = if (directions != null && directions.length() > 0) {
        directions.optJSONObject(0)
    } else null
    val summary = routeBlock?.optJSONObject("summary")

    val length = number(attributes, "Total_Length")
        .takeIf { it > 0 }
        ?: summary?.optDouble("totalLength", 0.0)
        ?: 0.0
    val minutes = number(attributes, "Total_Time")
        .takeIf { it > 0 }
        ?: summary?.optDouble("totalTime", 0.0)
        ?: 0.0

    val paths = feature.optJSONObject("geometry")?.optJSONArray("paths")
    val points = mutableListOf<GeoPoint>()
    if (paths != null && paths.length() > 0) {
        val path = paths.optJSONArray(0) ?: JSONArray()
        for (i in 0 until path.length()) {
            val coord = path.optJSONArray(i) ?: continue
            points += GeoPoint(coord.optDouble(1), coord.optDouble(0))
        }
    }

    val steps = mutableListOf<String>()
    val stepFeatures = routeBlock?.optJSONArray("features")
    if (stepFeatures != null) {
        for (i in 0 until minOf(stepFeatures.length(), 60)) {
            val step = stepFeatures.optJSONObject(i)?.optJSONObject("attributes") ?: continue
            val value = clean(step.optString("text"))
            if (value.isNotBlank()) steps += value
        }
    }

    return RoutePlan(
        distanceMeters = length,
        durationSeconds = minutes * 60,
        points = points,
        steps = steps,
    )
}

/** org.json 對 JSON null 會回 "null"，這裡統一清乾淨。 */
private fun text(obj: JSONObject, key: String): String =
    obj.optString(key).takeIf { it.isNotBlank() && it != "null" } ?: ""

/** 政府 API 部分欄位夾雜 <br/> 等 HTML，去除後壓縮空白。 */
private fun clean(value: String): String =
    value.replace(Regex("<br\\s*/?>", RegexOption.IGNORE_CASE), " ")
        .replace(Regex("<[^>]*>"), "")
        .replace("&amp;", "&")
        .replace("&nbsp;", " ")
        .replace(Regex("\\s+"), " ")
        .trim()

private fun extras(obj: JSONObject): List<Pair<String, String>> =
    obj.keys().asSequence()
        .mapNotNull { k ->
            val value = clean(obj.optString(k))
            if (value.isBlank()) null else k to value
        }
        .take(8)
        .toList()

private fun number(obj: JSONObject, vararg keys: String): Double {
    for (key in keys) {
        val value = obj.optDouble(key, Double.NaN)
        if (!value.isNaN()) return value
    }
    return 0.0
}